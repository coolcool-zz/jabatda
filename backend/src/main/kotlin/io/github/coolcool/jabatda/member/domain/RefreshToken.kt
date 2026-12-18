package io.github.coolcool.jabatda.member.domain

import io.github.coolcool.jabatda.common.domain.InvalidValueException
import io.github.coolcool.jabatda.common.domain.UserId
import java.time.Duration
import java.time.Instant

/**
 * 갱신 토큰. 로그인 상태를 이어 가기 위해 서버가 기억하는 값이며, 지우면 그 로그인이 끊긴다.
 *
 * 한 사용자가 여러 개를 가질 수 있다(여러 기기). 한 번 쓰면 지우고 새것을 발급하므로 상태 값이 없다.
 */
class RefreshToken private constructor(
    userId: UserId,
    token: String,
    expiresAt: Instant,
    id: Long = 0,
) {
    val id: Long = id

    /** 누구의 로그인인가. */
    val userId: UserId = userId

    /** 토큰 원문이 아니라 해시한 값. */
    val token: String = token

    /** 만료 시각. 이 시각부터는 쓸 수 없다. */
    val expiresAt: Instant = expiresAt

    fun isExpired(now: Instant): Boolean = !now.isBefore(expiresAt)

    /** 만료되었으면 예외를 던진다. */
    fun requireUsable(now: Instant) {
        if (isExpired(now)) {
            throw RefreshTokenExpiredException()
        }
    }

    override fun equals(other: Any?): Boolean =
        this === other || (other is RefreshToken && id != 0L && id == other.id)

    override fun hashCode(): Int = RefreshToken::class.hashCode()

    companion object {
        const val TOKEN_MAX_LENGTH = 255

        /**
         * 발급한다. [hashedToken]은 토큰 원문을 해시한 값이고, [validity]는 수명(설정값)이다.
         */
        fun issue(userId: UserId, hashedToken: String, now: Instant, validity: Duration): RefreshToken {
            if (hashedToken.isBlank() || hashedToken.length > TOKEN_MAX_LENGTH) {
                throw InvalidValueException("갱신 토큰 값이 올바르지 않다.")
            }
            if (validity.isZero || validity.isNegative) {
                throw InvalidValueException("갱신 토큰의 수명은 0보다 커야 한다.")
            }
            return RefreshToken(userId, hashedToken, now.plus(validity))
        }

        /**
         * 저장되어 있던 값으로 되살린다. 리포지토리 구현만 쓴다.
         * 새로 만드는 것이 아니므로 수명 같은 발급 규칙은 다시 검사하지 않는다.
         */
        fun restore(id: Long, userId: UserId, hashedToken: String, expiresAt: Instant): RefreshToken =
            RefreshToken(userId, hashedToken, expiresAt, id)
    }
}
