package io.github.coolcool.jabatda.member.application

import io.github.coolcool.jabatda.common.domain.UserId
import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration
import java.time.Instant

/** 접근 토큰을 발급한다. 구현은 infrastructure 계층에 둔다. */
interface AccessTokenIssuer {
    /** [userId]의 접근 토큰. [now]에 발급한 것으로 적는다. */
    fun issue(userId: UserId, now: Instant): String
}

/** 추측할 수 없는 값(갱신 토큰, 초대 코드)을 만들고 해시한다. 구현은 infrastructure 계층에 둔다. */
interface SecretTokens {
    /** 갱신 토큰 원문. 사용자에게만 주고 서버에는 [hash]한 값만 남긴다. */
    fun newRefreshToken(): String

    /** 초대 링크에 넣는 코드. */
    fun newInvitationCode(): String

    /** 같은 입력에 항상 같은 값을 돌려주는 단방향 해시. */
    fun hash(rawToken: String): String
}

/** 로그인 유지에 관한 설정값(`jabatda.auth`). */
@ConfigurationProperties("jabatda.auth")
data class AuthProperties(
    /** 접근 토큰에 서명하는 비밀값. 32바이트 이상이어야 한다. */
    val jwtSecret: String,
    val accessTokenValidity: Duration = Duration.ofMinutes(30),
    val refreshTokenValidity: Duration = Duration.ofDays(14),
    /** 갱신 토큰 쿠키를 HTTPS에서만 보내게 할지. HTTP로 띄우는 로컬 개발에서만 끈다. */
    val cookieSecure: Boolean = true,
    /** 서버 기동 때 만드는 최초 전체 관리자의 비밀번호. */
    val initialAdminPassword: String,
)
