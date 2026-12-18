package io.github.coolcool.jabatda.member.infrastructure

import io.github.coolcool.jabatda.common.domain.UserId
import io.github.coolcool.jabatda.member.domain.RefreshToken

object RefreshTokenMapper {
    fun toEntity(refreshToken: RefreshToken): RefreshTokenJpaEntity =
        RefreshTokenJpaEntity(
            id = refreshToken.id.takeIf { it != 0L },
            userId = refreshToken.userId.value,
            token = refreshToken.token,
            expiresAt = refreshToken.expiresAt,
        )

    fun toDomain(entity: RefreshTokenJpaEntity): RefreshToken =
        RefreshToken.restore(
            id = checkNotNull(entity.id) { "저장되지 않은 refresh_token 행은 도메인 객체로 바꿀 수 없다." },
            userId = UserId(entity.userId),
            hashedToken = entity.token,
            expiresAt = entity.expiresAt,
        )
}
