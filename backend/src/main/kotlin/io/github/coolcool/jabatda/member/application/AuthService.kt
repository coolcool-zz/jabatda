package io.github.coolcool.jabatda.member.application

import io.github.coolcool.jabatda.common.application.UnauthenticatedException
import io.github.coolcool.jabatda.common.domain.InvalidValueException
import io.github.coolcool.jabatda.member.domain.LoginId
import io.github.coolcool.jabatda.member.domain.PasswordService
import io.github.coolcool.jabatda.member.domain.RefreshToken
import io.github.coolcool.jabatda.member.domain.RefreshTokenRepository
import io.github.coolcool.jabatda.member.domain.User
import io.github.coolcool.jabatda.member.domain.UserRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

/** 비밀번호가 틀렸다. [reason]은 어떤 확인에서 틀렸는지다. */
class InvalidCredentialsException(val reason: Reason) : RuntimeException("비밀번호가 틀렸다.") {
    enum class Reason { LOGIN, CURRENT_PASSWORD, PASSWORD }
}

data class LoginCommand(val loginId: String, val password: String)

/** 로그인이나 토큰 갱신의 결과. [refreshToken]은 원문이며 이번 한 번만 사용자에게 준다. */
data class IssuedTokens(val accessToken: String, val refreshToken: String)

/** 로그인, 토큰 갱신, 로그아웃. */
@Service
class AuthService(
    private val userRepository: UserRepository,
    private val refreshTokenRepository: RefreshTokenRepository,
    private val passwordService: PasswordService,
    private val accessTokenIssuer: AccessTokenIssuer,
    private val secretTokens: SecretTokens,
    private val authProperties: AuthProperties,
    private val clock: Clock,
) {
    /** 없는 ID와 틀린 비밀번호는 같은 예외로 알린다. */
    @Transactional
    fun login(command: LoginCommand): IssuedTokens {
        val user = findByLoginId(command.loginId)?.takeIf { passwordService.verify(it, command.password) }
            ?: throw InvalidCredentialsException(InvalidCredentialsException.Reason.LOGIN)
        return issueTokens(user)
    }

    /** 갱신 토큰을 새 접근 토큰과 새 갱신 토큰으로 바꾼다. 쓴 갱신 토큰은 지운다. */
    @Transactional
    fun refresh(rawRefreshToken: String?): IssuedTokens {
        val refreshToken = find(rawRefreshToken) ?: throw UnauthenticatedException()
        refreshToken.requireUsable(clock.instant())
        val user = userRepository.findById(refreshToken.userId) ?: throw UnauthenticatedException()
        refreshTokenRepository.delete(refreshToken)
        return issueTokens(user)
    }

    /** 이 로그인의 갱신 토큰을 지운다. 이미 없으면 아무 일도 없다. */
    @Transactional
    fun logout(rawRefreshToken: String?) {
        find(rawRefreshToken)?.let(refreshTokenRepository::delete)
    }

    private fun findByLoginId(loginId: String): User? =
        try {
            userRepository.findByLoginId(LoginId(loginId))
        } catch (e: InvalidValueException) {
            // 형식이 틀린 ID로 가입한 사람은 없다.
            null
        }

    private fun find(rawRefreshToken: String?): RefreshToken? =
        rawRefreshToken?.takeIf { it.isNotBlank() }?.let { refreshTokenRepository.findByToken(secretTokens.hash(it)) }

    private fun issueTokens(user: User): IssuedTokens {
        val now = clock.instant()
        val rawRefreshToken = secretTokens.newRefreshToken()
        refreshTokenRepository.save(
            RefreshToken.issue(user.id, secretTokens.hash(rawRefreshToken), now, authProperties.refreshTokenValidity),
        )
        return IssuedTokens(accessTokenIssuer.issue(user.id, now), rawRefreshToken)
    }
}
