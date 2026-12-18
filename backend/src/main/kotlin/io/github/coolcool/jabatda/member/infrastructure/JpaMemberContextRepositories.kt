package io.github.coolcool.jabatda.member.infrastructure

import io.github.coolcool.jabatda.common.domain.MemberId
import io.github.coolcool.jabatda.common.domain.MemberRole
import io.github.coolcool.jabatda.common.domain.TagId
import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.common.domain.UserId
import io.github.coolcool.jabatda.member.domain.Email
import io.github.coolcool.jabatda.member.domain.Invitation
import io.github.coolcool.jabatda.member.domain.InvitationRepository
import io.github.coolcool.jabatda.member.domain.InvitationToken
import io.github.coolcool.jabatda.member.domain.LoginId
import io.github.coolcool.jabatda.member.domain.Member
import io.github.coolcool.jabatda.member.domain.MemberRepository
import io.github.coolcool.jabatda.member.domain.RefreshToken
import io.github.coolcool.jabatda.member.domain.RefreshTokenRepository
import io.github.coolcool.jabatda.member.domain.User
import io.github.coolcool.jabatda.member.domain.UserRepository
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Repository

/*
 * 저장은 도메인 객체를 영속성 엔티티로 옮겨 담아 넘긴다. ID가 없으면 새 행을 넣고, 있으면 그 행을 고친다.
 * 넘겨받은 도메인 객체에는 ID가 채워지지 않으므로, 호출한 쪽은 돌려받은 객체를 써야 한다.
 */

@Repository
class JpaUserRepository(private val jpa: UserJpaRepository) : UserRepository {
    override fun findById(id: UserId): User? = jpa.findByIdOrNull(id.value)?.let(UserMapper::toDomain)

    override fun findByLoginId(loginId: LoginId): User? = jpa.findByLoginId(loginId.value)?.let(UserMapper::toDomain)

    override fun existsByLoginId(loginId: LoginId): Boolean = jpa.existsByLoginId(loginId.value)

    override fun existsByEmail(email: Email): Boolean = jpa.existsByEmail(email.value)

    override fun findAllByIds(ids: Collection<UserId>): List<User> =
        jpa.findAllById(ids.map { it.value }).map(UserMapper::toDomain)

    override fun findAllSystemAdmins(): List<User> =
        jpa.findAllBySystemAdminTrueOrderByIdAsc().map(UserMapper::toDomain)

    override fun save(user: User): User = UserMapper.toDomain(jpa.saveAndFlush(UserMapper.toEntity(user)))

    override fun delete(user: User) {
        jpa.deleteById(user.id.value)
    }
}

@Repository
class JpaMemberRepository(private val jpa: MemberJpaRepository) : MemberRepository {
    override fun findById(id: MemberId): Member? = jpa.findByIdOrNull(id.value)?.let(MemberMapper::toDomain)

    override fun findByUserId(userId: UserId): Member? = jpa.findByUserId(userId.value)?.let(MemberMapper::toDomain)

    override fun countByTenantIdAndRole(tenantId: TenantId, role: MemberRole): Long =
        jpa.findAllByTenantIdAndRoleForUpdate(tenantId.value, role).size.toLong()

    override fun findAllByTenantId(tenantId: TenantId): List<Member> =
        jpa.findAllByTenantIdOrderByIdAsc(tenantId.value).map(MemberMapper::toDomain)

    override fun findAllByTagId(tagId: TagId): List<Member> =
        jpa.findAllByTagId(tagId.value).map(MemberMapper::toDomain)

    override fun save(member: Member): Member = MemberMapper.toDomain(jpa.saveAndFlush(MemberMapper.toEntity(member)))

    override fun delete(member: Member) {
        jpa.deleteById(member.id.value)
    }
}

@Repository
class JpaInvitationRepository(private val jpa: InvitationJpaRepository) : InvitationRepository {
    override fun findByToken(token: InvitationToken): Invitation? =
        jpa.findByToken(token.value)?.let(InvitationMapper::toDomain)

    override fun findByTokenForUpdate(token: InvitationToken): Invitation? =
        jpa.findByTokenForUpdate(token.value)?.let(InvitationMapper::toDomain)

    override fun findAllByTenantId(tenantId: TenantId?): List<Invitation> {
        val entities =
            if (tenantId == null) jpa.findAllByTenantIdIsNullOrderByIdAsc()
            else jpa.findAllByTenantIdOrderByIdAsc(tenantId.value)
        return entities.map(InvitationMapper::toDomain)
    }

    override fun save(invitation: Invitation): Invitation =
        InvitationMapper.toDomain(jpa.saveAndFlush(InvitationMapper.toEntity(invitation)))

    override fun deleteAllByTenantId(tenantId: TenantId) {
        jpa.deleteAllByTenantId(tenantId.value)
    }
}

@Repository
class JpaRefreshTokenRepository(private val jpa: RefreshTokenJpaRepository) : RefreshTokenRepository {
    override fun findByToken(hashedToken: String): RefreshToken? =
        jpa.findByToken(hashedToken)?.let(RefreshTokenMapper::toDomain)

    override fun save(refreshToken: RefreshToken): RefreshToken =
        RefreshTokenMapper.toDomain(jpa.saveAndFlush(RefreshTokenMapper.toEntity(refreshToken)))

    override fun delete(refreshToken: RefreshToken) {
        jpa.deleteById(refreshToken.id)
    }

    override fun deleteAllByUserId(userId: UserId) {
        jpa.deleteAllByUserId(userId.value)
    }

    override fun deleteAllByUserIdExcept(userId: UserId, keep: RefreshToken) {
        jpa.deleteAllByUserIdExcept(userId.value, keep.id)
    }
}
