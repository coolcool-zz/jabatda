package io.github.coolcool.jabatda.member.domain

import io.github.coolcool.jabatda.common.domain.TagId
import io.github.coolcool.jabatda.common.domain.DomainException
import io.github.coolcool.jabatda.common.domain.MemberId
import io.github.coolcool.jabatda.common.domain.MemberRole
import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.common.domain.UserId
import io.github.coolcool.jabatda.common.domain.withGeneratedId
import java.time.ZoneId

class FakeUserRepository : UserRepository {
    val users = mutableListOf<User>()
    private var sequence = 0L

    override fun findById(id: UserId): User? = users.find { it.id == id }
    override fun findByLoginId(loginId: LoginId): User? = users.find { it.loginId == loginId }
    override fun existsByLoginId(loginId: LoginId): Boolean = users.any { it.loginId == loginId }
    override fun existsByEmail(email: Email): Boolean = users.any { it.email == email }
    override fun save(user: User): User {
        if (user.id.value == 0L) {
            users += user.withGeneratedId(++sequence)
        }
        return user
    }

    override fun delete(user: User) {
        users.removeIf { it.id == user.id }
    }

    override fun findAllByIds(ids: Collection<UserId>): List<User> = users.filter { it.id in ids }

    override fun findAllSystemAdmins(): List<User> = users.filter { it.systemAdmin }
}

class FakeMemberRepository : MemberRepository {
    val members = mutableListOf<Member>()
    private var sequence = 0L

    override fun findById(id: MemberId): Member? = members.find { it.id == id }
    override fun findByUserId(userId: UserId): Member? = members.find { it.userId == userId }
    override fun countByTenantIdAndRole(tenantId: TenantId, role: MemberRole): Long =
        members.count { it.tenantId == tenantId && it.role == role }.toLong()

    override fun save(member: Member): Member {
        if (member.id.value == 0L) {
            members += member.withGeneratedId(++sequence)
        }
        return member
    }

    override fun delete(member: Member) {
        members.removeIf { it.id == member.id }
    }

    override fun findAllByTenantId(tenantId: TenantId): List<Member> = members.filter { it.tenantId == tenantId }

    override fun findAllByTagId(tagId: TagId): List<Member> = members.filter { tagId in it.tagIds }
}

class FakeRefreshTokenRepository : RefreshTokenRepository {
    val tokens = mutableListOf<RefreshToken>()
    private var sequence = 0L

    override fun findByToken(hashedToken: String): RefreshToken? = tokens.find { it.token == hashedToken }
    override fun save(refreshToken: RefreshToken): RefreshToken {
        if (refreshToken.id == 0L) {
            tokens += refreshToken.withGeneratedId(++sequence)
        }
        return refreshToken
    }

    override fun delete(refreshToken: RefreshToken) {
        tokens.removeIf { it.id == refreshToken.id }
    }

    override fun deleteAllByUserId(userId: UserId) {
        tokens.removeIf { it.userId == userId }
    }

    override fun deleteAllByUserIdExcept(userId: UserId, keep: RefreshToken) {
        tokens.removeIf { it.userId == userId && it.id != keep.id }
    }

    fun tokensOf(userId: UserId): List<String> = tokens.filter { it.userId == userId }.map { it.token }
}

class TenantAlreadyExists : DomainException("이미 있는 tenant다.")

class FakeTenantCreator : TenantCreator {
    val created = mutableMapOf<TenantId, String>()
    val timezones = mutableMapOf<TenantId, ZoneId>()

    override fun create(id: TenantId, name: String, timezone: ZoneId) {
        if (id in created) {
            throw TenantAlreadyExists()
        }
        created[id] = name
        timezones[id] = timezone
    }
}

object FakeTemporaryPasswordGenerator : TemporaryPasswordGenerator {
    const val VALUE = "temp-1234!"

    override fun generate(): String = VALUE
}
