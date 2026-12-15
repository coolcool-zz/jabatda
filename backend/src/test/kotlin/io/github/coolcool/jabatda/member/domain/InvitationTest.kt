package io.github.coolcool.jabatda.member.domain

import io.github.coolcool.jabatda.common.domain.Actor
import io.github.coolcool.jabatda.common.domain.InvalidValueException
import io.github.coolcool.jabatda.common.domain.MemberId
import io.github.coolcool.jabatda.common.domain.MemberRole
import io.github.coolcool.jabatda.common.domain.PermissionDeniedException
import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.common.domain.UserId
import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class InvitationTest {

    private val now = Instant.parse("2026-12-12T00:00:00Z")
    private val expiresAt = now.plus(Duration.ofDays(7))
    private val token = InvitationToken("token-1")
    private val tenantId = TenantId("acme")
    private val systemAdmin = Actor.SystemAdmin(UserId(1))
    private val tenantAdmin = Actor.TenantMember(UserId(2), tenantId, MemberId(20), MemberRole.ADMIN)
    private val ordinaryMember = Actor.TenantMember(UserId(3), tenantId, MemberId(30), MemberRole.MEMBER)
    private val otherTenantAdmin = Actor.TenantMember(UserId(4), TenantId("other"), MemberId(40), MemberRole.ADMIN)

    private fun memberInvitation(expiresAt: Instant? = this.expiresAt) =
        Invitation.forMember(tenantAdmin, tenantId, token, expiresAt, now)

    private fun tenantCreationInvitation() = Invitation.forTenantCreation(systemAdmin, token, expiresAt, now)

    @Test
    fun `구성원 초대는 tenant를 가지고 tenant 생성 초대는 가지지 않는다`() {
        assertEquals(TenantId("acme"), memberInvitation().tenantId)
        assertEquals(InvitationKind.MEMBER, memberInvitation().kind)
        assertNull(tenantCreationInvitation().tenantId)
        assertEquals(InvitationKind.TENANT_CREATION, tenantCreationInvitation().kind)
    }

    @Test
    fun `구성원 초대는 그 tenant의 관리자와 전체 관리자만 만들 수 있다`() {
        assertEquals(UserId(2), memberInvitation().invitedBy)
        assertEquals(UserId(1), Invitation.forMember(systemAdmin, tenantId, token, null, now).invitedBy)
        assertFailsWith<PermissionDeniedException> { Invitation.forMember(ordinaryMember, tenantId, token, null, now) }
        assertFailsWith<PermissionDeniedException> { Invitation.forMember(otherTenantAdmin, tenantId, token, null, now) }
    }

    @Test
    fun `tenant 생성 초대는 전체 관리자만 만들 수 있다`() {
        assertFailsWith<PermissionDeniedException> { Invitation.forTenantCreation(tenantAdmin, token, null, now) }
    }

    @Test
    fun `구성원 초대는 그 tenant를 관리할 수 있는 사람이 폐기한다`() {
        assertFailsWith<PermissionDeniedException> { memberInvitation().revoke(ordinaryMember) }
        assertFailsWith<PermissionDeniedException> { memberInvitation().revoke(otherTenantAdmin) }
        memberInvitation().revoke(tenantAdmin)
    }

    @Test
    fun `tenant 생성 초대는 전체 관리자만 폐기한다`() {
        assertFailsWith<PermissionDeniedException> { tenantCreationInvitation().revoke(tenantAdmin) }
        tenantCreationInvitation().revoke(systemAdmin)
    }

    @Test
    fun `종류가 다른 방식으로는 수락할 수 없다`() {
        assertFailsWith<InvitationKindMismatchException> {
            memberInvitation().requireAcceptable(InvitationKind.TENANT_CREATION, now)
        }
        memberInvitation().requireAcceptable(InvitationKind.MEMBER, now)
    }

    @Test
    fun `만료 시각이 현재보다 뒤가 아니면 만들 수 없다`() {
        assertFailsWith<InvalidValueException> { memberInvitation(expiresAt = now) }
        assertFailsWith<InvalidValueException> { memberInvitation(expiresAt = now.minusSeconds(1)) }
    }

    @Test
    fun `구성원 초대는 여러 번 수락할 수 있다`() {
        val invitation = memberInvitation()

        invitation.accept(now)
        invitation.accept(now.plusSeconds(60))

        assertEquals(InvitationStatus.ACTIVE, invitation.status)
    }

    @Test
    fun `tenant 생성 초대는 한 번만 수락할 수 있다`() {
        val invitation = tenantCreationInvitation()

        invitation.accept(now)

        assertEquals(InvitationStatus.USED, invitation.status)
        assertFailsWith<InvitationAlreadyUsedException> { invitation.accept(now) }
    }

    @Test
    fun `만료 시각 직전까지 수락할 수 있고 만료 시각부터는 수락할 수 없다`() {
        val invitation = memberInvitation()

        invitation.accept(expiresAt.minusNanos(1))

        assertFailsWith<InvitationExpiredException> { invitation.accept(expiresAt) }
        assertFailsWith<InvitationExpiredException> { invitation.accept(expiresAt.plusSeconds(1)) }
    }

    @Test
    fun `만료 시각이 없는 초대는 만료되지 않는다`() {
        memberInvitation(expiresAt = null).accept(now.plus(Duration.ofDays(3650)))
    }

    @Test
    fun `폐기된 초대는 수락할 수 없다`() {
        val invitation = memberInvitation(expiresAt = null)

        invitation.revoke(systemAdmin)

        assertEquals(InvitationStatus.REVOKED, invitation.status)
        assertFailsWith<InvitationRevokedException> { invitation.accept(now) }
    }

    @Test
    fun `만료된 tenant 생성 초대를 수락하려다 실패하면 상태가 바뀌지 않는다`() {
        val invitation = tenantCreationInvitation()

        assertFailsWith<InvitationExpiredException> { invitation.accept(expiresAt) }

        assertEquals(InvitationStatus.ACTIVE, invitation.status)
    }

    @Test
    fun `이미 쓰인 초대는 폐기할 수 없다`() {
        val invitation = tenantCreationInvitation()
        invitation.accept(now)

        assertFailsWith<InvitationAlreadyUsedException> { invitation.revoke(systemAdmin) }
        assertEquals(InvitationStatus.USED, invitation.status)
    }
}
