package io.github.coolcool.jabatda.member.domain

import io.github.coolcool.jabatda.common.domain.UserId

interface RefreshTokenRepository {
    /** [hashedToken]은 토큰 원문을 해시한 값이다. 없으면 `null`. 만료 여부와 상관없이 돌려준다. */
    fun findByToken(hashedToken: String): RefreshToken?

    fun save(refreshToken: RefreshToken): RefreshToken

    fun delete(refreshToken: RefreshToken)

    /** 그 사용자의 갱신 토큰을 모두 지운다. */
    fun deleteAllByUserId(userId: UserId)

    /** 그 사용자의 갱신 토큰 중 [keep]만 남기고 모두 지운다. */
    fun deleteAllByUserIdExcept(userId: UserId, keep: RefreshToken)
}
