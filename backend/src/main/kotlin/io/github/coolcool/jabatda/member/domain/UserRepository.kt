package io.github.coolcool.jabatda.member.domain

import io.github.coolcool.jabatda.common.domain.UserId

interface UserRepository {
    /** 없으면 `null`. */
    fun findById(id: UserId): User?

    /** 없으면 `null`. */
    fun findByLoginId(loginId: LoginId): User?

    fun existsByLoginId(loginId: LoginId): Boolean

    fun existsByEmail(email: Email): Boolean

    /** 저장하고, ID가 발급된 객체를 돌려준다. */
    fun save(user: User): User

    fun delete(user: User)

    /** [ids]에 해당하는 사용자. 없는 ID는 건너뛴다. 순서는 보장하지 않는다. */
    fun findAllByIds(ids: Collection<UserId>): List<User>

    /** 전체 관리자 계정 전부. ID 순이다. */
    fun findAllSystemAdmins(): List<User>
}
