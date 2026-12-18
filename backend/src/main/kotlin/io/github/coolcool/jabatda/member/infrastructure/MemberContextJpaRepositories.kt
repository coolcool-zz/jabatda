package io.github.coolcool.jabatda.member.infrastructure

import io.github.coolcool.jabatda.common.domain.MemberRole
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface UserJpaRepository : JpaRepository<UserJpaEntity, Long> {
    fun findByLoginId(loginId: String): UserJpaEntity?

    fun existsByLoginId(loginId: String): Boolean

    fun existsByEmail(email: String): Boolean

    fun findAllBySystemAdminTrueOrderByIdAsc(): List<UserJpaEntity>
}

interface MemberJpaRepository : JpaRepository<MemberJpaEntity, Long> {
    fun findByUserId(userId: Long): MemberJpaEntity?

    fun findAllByTenantIdOrderByIdAsc(tenantId: String): List<MemberJpaEntity>

    /** 센 행을 잠그려고 수를 세지 않고 행을 읽는다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from MemberJpaEntity m where m.tenantId = :tenantId and m.role = :role")
    fun findAllByTenantIdAndRoleForUpdate(
        @Param("tenantId") tenantId: String,
        @Param("role") role: MemberRole,
    ): List<MemberJpaEntity>

    @Query("select m from MemberJpaEntity m where :tagId member of m.tagIds")
    fun findAllByTagId(@Param("tagId") tagId: Long): List<MemberJpaEntity>
}

interface InvitationJpaRepository : JpaRepository<InvitationJpaEntity, Long> {
    fun findByToken(token: String): InvitationJpaEntity?

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from InvitationJpaEntity i where i.token = :token")
    fun findByTokenForUpdate(@Param("token") token: String): InvitationJpaEntity?

    fun findAllByTenantIdOrderByIdAsc(tenantId: String): List<InvitationJpaEntity>

    fun findAllByTenantIdIsNullOrderByIdAsc(): List<InvitationJpaEntity>

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from InvitationJpaEntity i where i.tenantId = :tenantId")
    fun deleteAllByTenantId(@Param("tenantId") tenantId: String)
}

interface RefreshTokenJpaRepository : JpaRepository<RefreshTokenJpaEntity, Long> {
    fun findByToken(token: String): RefreshTokenJpaEntity?

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from RefreshTokenJpaEntity t where t.userId = :userId")
    fun deleteAllByUserId(@Param("userId") userId: Long)

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from RefreshTokenJpaEntity t where t.userId = :userId and t.id <> :keepId")
    fun deleteAllByUserIdExcept(@Param("userId") userId: Long, @Param("keepId") keepId: Long)
}
