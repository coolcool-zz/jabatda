package io.github.coolcool.jabatda.member.infrastructure

import io.github.coolcool.jabatda.common.domain.MemberId
import io.github.coolcool.jabatda.common.domain.MemberRole
import io.github.coolcool.jabatda.common.domain.TagId
import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.common.domain.UserId
import io.github.coolcool.jabatda.member.domain.Email
import io.github.coolcool.jabatda.member.domain.FakePasswordHasher
import io.github.coolcool.jabatda.member.domain.Invitation
import io.github.coolcool.jabatda.member.domain.InvitationKind
import io.github.coolcool.jabatda.member.domain.InvitationStatus
import io.github.coolcool.jabatda.member.domain.InvitationToken
import io.github.coolcool.jabatda.member.domain.LoginId
import io.github.coolcool.jabatda.member.domain.Member
import io.github.coolcool.jabatda.member.domain.PasswordHash
import io.github.coolcool.jabatda.member.domain.RefreshToken
import io.github.coolcool.jabatda.member.domain.User
import io.github.coolcool.jabatda.member.domain.UserStatus
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class MemberContextMapperTest {
    private val expiresAt = Instant.parse("2026-12-31T00:00:00Z")

    @Test
    fun `User를 엔티티로 바꿨다가 되돌리면 모든 값이 그대로다`() {
        val user = User.restore(
            id = UserId(7),
            systemAdmin = true,
            loginId = LoginId("hong.gildong"),
            name = "홍길동",
            email = Email("hong@example.com"),
            password = PasswordHash("hashed-value"),
            status = UserStatus.LOCKED,
            failedLoginCount = 6,
            mustChangePassword = true,
        )

        val entity = UserMapper.toEntity(user)
        val restored = UserMapper.toDomain(entity)

        assertEquals(7, entity.id)
        assertEquals(user.id, restored.id)
        assertEquals(true, restored.systemAdmin)
        assertEquals(user.loginId, restored.loginId)
        assertEquals("홍길동", restored.name)
        assertEquals(user.email, restored.email)
        assertEquals(user.password, restored.password)
        assertEquals(UserStatus.LOCKED, restored.status)
        assertEquals(6, restored.failedLoginCount)
        assertEquals(true, restored.mustChangePassword)
    }

    @Test
    fun `아직 저장하지 않은 User의 엔티티에는 ID가 없다`() {
        val user = User.signUp(LoginId("hong.gildong"), "홍길동", Email("hong@example.com"), "pass-1234!", FakePasswordHasher)

        assertNull(UserMapper.toEntity(user).id)
    }

    @Test
    fun `ID가 없는 엔티티는 도메인 객체로 바꿀 수 없다`() {
        val entity = UserMapper.toEntity(
            User.signUp(LoginId("hong.gildong"), "홍길동", Email("hong@example.com"), "pass-1234!", FakePasswordHasher),
        )

        assertFailsWith<IllegalStateException> { UserMapper.toDomain(entity) }
    }

    @Test
    fun `Member를 엔티티로 바꿨다가 되돌리면 태그까지 모든 값이 그대로다`() {
        val member = Member.restore(MemberId(3), TenantId("acme"), UserId(7), MemberRole.ADMIN, setOf(TagId(11), TagId(12)))

        val entity = MemberMapper.toEntity(member)
        val restored = MemberMapper.toDomain(entity)

        assertEquals(3, entity.id)
        assertEquals(setOf(11L, 12L), entity.tagIds)
        assertEquals(member.id, restored.id)
        assertEquals(member.tenantId, restored.tenantId)
        assertEquals(member.userId, restored.userId)
        assertEquals(MemberRole.ADMIN, restored.role)
        assertEquals(setOf(TagId(11), TagId(12)), restored.tagIds)
    }

    @Test
    fun `구성원 초대를 엔티티로 바꿨다가 되돌리면 모든 값이 그대로다`() {
        val invitation = Invitation.restore(
            id = 5,
            kind = InvitationKind.MEMBER,
            tenantId = TenantId("acme"),
            token = InvitationToken("token-value"),
            expiresAt = expiresAt,
            invitedBy = UserId(7),
            status = InvitationStatus.REVOKED,
        )

        val restored = InvitationMapper.toDomain(InvitationMapper.toEntity(invitation))

        assertEquals(5, restored.id)
        assertEquals(InvitationKind.MEMBER, restored.kind)
        assertEquals(TenantId("acme"), restored.tenantId)
        assertEquals(invitation.token, restored.token)
        assertEquals(expiresAt, restored.expiresAt)
        assertEquals(UserId(7), restored.invitedBy)
        assertEquals(InvitationStatus.REVOKED, restored.status)
    }

    @Test
    fun `tenant 생성 초대는 tenant와 만료 시각이 비어 있는 채로 오간다`() {
        val invitation = Invitation.restore(
            id = 6,
            kind = InvitationKind.TENANT_CREATION,
            tenantId = null,
            token = InvitationToken("token-value"),
            expiresAt = null,
            invitedBy = UserId(1),
            status = InvitationStatus.USED,
        )

        val entity = InvitationMapper.toEntity(invitation)
        val restored = InvitationMapper.toDomain(entity)

        assertNull(entity.tenantId)
        assertNull(entity.expiresAt)
        assertNull(restored.tenantId)
        assertNull(restored.expiresAt)
        assertEquals(InvitationKind.TENANT_CREATION, restored.kind)
        assertEquals(InvitationStatus.USED, restored.status)
    }

    @Test
    fun `RefreshToken을 엔티티로 바꿨다가 되돌리면 모든 값이 그대로다`() {
        val refreshToken = RefreshToken.restore(9, UserId(7), "hashed-token", expiresAt)

        val restored = RefreshTokenMapper.toDomain(RefreshTokenMapper.toEntity(refreshToken))

        assertEquals(9, restored.id)
        assertEquals(UserId(7), restored.userId)
        assertEquals("hashed-token", restored.token)
        assertEquals(expiresAt, restored.expiresAt)
    }
}
