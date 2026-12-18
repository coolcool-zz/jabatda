package io.github.coolcool.jabatda.member.infrastructure

import com.nimbusds.jose.jwk.source.ImmutableSecret
import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.common.domain.UserId
import io.github.coolcool.jabatda.member.application.AccessTokenIssuer
import io.github.coolcool.jabatda.member.application.AuthProperties
import io.github.coolcool.jabatda.member.application.InitialAdminService
import io.github.coolcool.jabatda.member.application.SecretTokens
import io.github.coolcool.jabatda.member.domain.AccountAdministration
import io.github.coolcool.jabatda.member.domain.AccountRegistrar
import io.github.coolcool.jabatda.member.domain.MemberRepository
import io.github.coolcool.jabatda.member.domain.PasswordHash
import io.github.coolcool.jabatda.member.domain.PasswordHasher
import io.github.coolcool.jabatda.member.domain.PasswordService
import io.github.coolcool.jabatda.member.domain.RawPassword
import io.github.coolcool.jabatda.member.domain.RefreshTokenRepository
import io.github.coolcool.jabatda.member.domain.TemporaryPasswordGenerator
import io.github.coolcool.jabatda.member.domain.TenantCreator
import io.github.coolcool.jabatda.member.domain.UserRepository
import io.github.coolcool.jabatda.tenant.domain.TenantRegistrar
import org.springframework.boot.ApplicationRunner
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.security.oauth2.jose.jws.MacAlgorithm
import org.springframework.security.oauth2.jwt.JwsHeader
import org.springframework.security.oauth2.jwt.JwtClaimsSet
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.security.oauth2.jwt.JwtEncoder
import org.springframework.security.oauth2.jwt.JwtEncoderParameters
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder
import org.springframework.stereotype.Component
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Instant
import java.time.ZoneId
import java.util.Base64
import java.util.HexFormat
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

/** `member` 컨텍스트의 도메인 서비스를 빈으로 등록하고, 접근 토큰의 서명과 검증을 설정한다. */
@Configuration
@EnableConfigurationProperties(AuthProperties::class)
class MemberContextConfig {
    @Bean
    fun passwordService(refreshTokenRepository: RefreshTokenRepository, passwordHasher: PasswordHasher) =
        PasswordService(refreshTokenRepository, passwordHasher)

    @Bean
    fun accountRegistrar(
        userRepository: UserRepository,
        memberRepository: MemberRepository,
        tenantCreator: TenantCreator,
        passwordHasher: PasswordHasher,
        temporaryPasswordGenerator: TemporaryPasswordGenerator,
    ) = AccountRegistrar(userRepository, memberRepository, tenantCreator, passwordHasher, temporaryPasswordGenerator)

    @Bean
    fun accountAdministration(
        userRepository: UserRepository,
        memberRepository: MemberRepository,
        refreshTokenRepository: RefreshTokenRepository,
        passwordService: PasswordService,
        passwordHasher: PasswordHasher,
        temporaryPasswordGenerator: TemporaryPasswordGenerator,
    ) = AccountAdministration(
        userRepository, memberRepository, refreshTokenRepository, passwordService, passwordHasher,
        temporaryPasswordGenerator,
    )

    /** 접근 토큰은 대칭 키(HS256)로 서명한다. 발급하는 서버와 확인하는 서버가 같아서 키를 나눠 가질 상대가 없다. */
    @Bean
    fun jwtSigningKey(authProperties: AuthProperties): SecretKey {
        val secret = authProperties.jwtSecret.toByteArray(Charsets.UTF_8)
        require(secret.size >= MIN_SECRET_BYTES) { "jabatda.auth.jwt-secret은 ${MIN_SECRET_BYTES}바이트 이상이어야 합니다." }
        return SecretKeySpec(secret, "HmacSHA256")
    }

    @Bean
    fun jwtEncoder(jwtSigningKey: SecretKey): JwtEncoder = NimbusJwtEncoder(ImmutableSecret(jwtSigningKey))

    /** 서명과 만료 시각을 확인한다. */
    @Bean
    fun jwtDecoder(jwtSigningKey: SecretKey): JwtDecoder =
        NimbusJwtDecoder.withSecretKey(jwtSigningKey).macAlgorithm(MacAlgorithm.HS256).build()

    /** 서버가 뜰 때 최초 전체 관리자 계정을 준비한다. */
    @Bean
    fun initialAdminRunner(initialAdminService: InitialAdminService) = ApplicationRunner { initialAdminService.prepare() }

    private companion object {
        const val MIN_SECRET_BYTES = 32
    }
}

/** tenant 생성을 `tenant` 컨텍스트의 도메인 서비스에 연결한다. */
@Component
class TenantCreatorAdapter(private val tenantRegistrar: TenantRegistrar) : TenantCreator {
    override fun create(id: TenantId, name: String, timezone: ZoneId) {
        tenantRegistrar.register(id, name, timezone)
    }
}

/** BCrypt로 해시한다. 해시 값에 솔트와 강도가 함께 들어 있어 따로 저장할 것이 없다. */
@Component
class BCryptPasswordHasher : PasswordHasher {
    private val encoder = BCryptPasswordEncoder()

    override fun hash(password: RawPassword): PasswordHash = PasswordHash(checkNotNull(encoder.encode(password.value)))

    override fun matches(rawPassword: String, hash: PasswordHash): Boolean = encoder.matches(rawPassword, hash.value)
}

/**
 * `Tmp-` + 임의의 영문·숫자 12자 + `-` + 숫자 한 자리. 영문, 숫자, 특수문자를 항상 포함하므로 비밀번호 규칙을 만족한다.
 * 헷갈리기 쉬운 글자(0, O, 1, l, I)는 쓰지 않는다. 관리자가 사람에게 전해 줘야 하는 값이기 때문이다.
 */
@Component
class RandomTemporaryPasswordGenerator : TemporaryPasswordGenerator {
    private val random = SecureRandom()

    override fun generate(): String {
        val body = (1..BODY_LENGTH).map { ALPHABET[random.nextInt(ALPHABET.length)] }.joinToString("")
        return "Tmp-$body-${DIGITS[random.nextInt(DIGITS.length)]}"
    }

    private companion object {
        const val BODY_LENGTH = 12
        const val ALPHABET = "abcdefghijkmnpqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        const val DIGITS = "23456789"
    }
}

@Component
class RandomSecretTokens : SecretTokens {
    private val random = SecureRandom()

    override fun newRefreshToken(): String = randomText(REFRESH_TOKEN_BYTES)

    override fun newInvitationCode(): String = randomText(INVITATION_CODE_BYTES)

    /** SHA-256. 입력이 충분히 긴 임의의 값이라 솔트 없이도 원문을 되찾을 수 없다. */
    override fun hash(rawToken: String): String =
        HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(rawToken.toByteArray(Charsets.UTF_8)))

    /** 주소에 그대로 넣을 수 있는 글자(영문, 숫자, `-`, `_`)만 쓴다. */
    private fun randomText(bytes: Int): String {
        val buffer = ByteArray(bytes)
        random.nextBytes(buffer)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(buffer)
    }

    private companion object {
        const val REFRESH_TOKEN_BYTES = 32
        const val INVITATION_CODE_BYTES = 24
    }
}

/** 접근 토큰은 JWT다. 주인(`sub`)에 사용자 ID만 담는다. 역할과 소속은 요청마다 DB에서 읽으므로 토큰에 넣지 않는다. */
@Component
class JwtAccessTokenIssuer(
    private val jwtEncoder: JwtEncoder,
    private val authProperties: AuthProperties,
) : AccessTokenIssuer {
    override fun issue(userId: UserId, now: Instant): String {
        val claims = JwtClaimsSet.builder()
            .subject(userId.value.toString())
            .issuedAt(now)
            .expiresAt(now.plus(authProperties.accessTokenValidity))
            .build()
        val header = JwsHeader.with(MacAlgorithm.HS256).build()
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).tokenValue
    }
}
