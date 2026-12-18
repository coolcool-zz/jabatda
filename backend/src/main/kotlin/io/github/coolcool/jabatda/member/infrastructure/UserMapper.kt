package io.github.coolcool.jabatda.member.infrastructure

import io.github.coolcool.jabatda.common.domain.UserId
import io.github.coolcool.jabatda.member.domain.Email
import io.github.coolcool.jabatda.member.domain.LoginId
import io.github.coolcool.jabatda.member.domain.PasswordHash
import io.github.coolcool.jabatda.member.domain.User

object UserMapper {
    fun toEntity(user: User): UserJpaEntity =
        UserJpaEntity(
            id = user.id.value.takeIf { it != 0L },
            systemAdmin = user.systemAdmin,
            loginId = user.loginId.value,
            name = user.name,
            email = user.email.value,
            password = user.password.value,
            status = user.status,
            failedLoginCount = user.failedLoginCount,
            mustChangePassword = user.mustChangePassword,
        )

    fun toDomain(entity: UserJpaEntity): User =
        User.restore(
            id = UserId(checkNotNull(entity.id) { "저장되지 않은 users 행은 도메인 객체로 바꿀 수 없다." }),
            systemAdmin = entity.systemAdmin,
            loginId = LoginId(entity.loginId),
            name = entity.name,
            email = Email(entity.email),
            password = PasswordHash(entity.password),
            status = entity.status,
            failedLoginCount = entity.failedLoginCount,
            mustChangePassword = entity.mustChangePassword,
        )
}
