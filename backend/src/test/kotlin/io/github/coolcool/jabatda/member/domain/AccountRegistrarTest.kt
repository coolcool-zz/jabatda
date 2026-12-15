package io.github.coolcool.jabatda.member.domain

import io.github.coolcool.jabatda.common.domain.Actor
import io.github.coolcool.jabatda.common.domain.InvalidValueException
import io.github.coolcool.jabatda.common.domain.MemberId
import io.github.coolcool.jabatda.common.domain.MemberRole
import io.github.coolcool.jabatda.common.domain.PermissionDeniedException
import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.common.domain.UserId
import java.time.Instant
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AccountRegistrarTest {

    private val now = Instant.parse("2026-12-12T00:00:00Z")
    private val acme = TenantId("acme")
    private val paris = ZoneId.of("Europe/Paris")
    private val systemAdmin = Actor.SystemAdmin(UserId(900))
    private val tenantAdmin = Actor.TenantMember(UserId(901), acme, MemberId(901), MemberRole.ADMIN)

    private val users = FakeUserRepository()
    private val members = FakeMemberRepository()
    private val tenants = FakeTenantCreator()
    private val registrar =
        AccountRegistrar(users, members, tenants, FakePasswordHasher, FakeTemporaryPasswordGenerator)

    private val account = NewAccount(LoginId("jiin.oh"), "지인", Email("jiin@example.com"))
    private val password = "passw0rd!"

    private fun memberInvitation() = Invitation.forMember(systemAdmin, acme, InvitationToken("m"), null, now)
    private fun tenantInvitation() = Invitation.forTenantCreation(systemAdmin, InvitationToken("t"), null, now)

    private fun assertNothingCreated() {
        assertTrue(users.users.isEmpty())
        assertTrue(members.members.isEmpty())
        assertTrue(tenants.created.isEmpty())
    }

    @Test
    fun `구성원 초대를 수락하면 초대에 적힌 tenant의 일반 사용자가 된다`() {
        val invitation = memberInvitation()

        val member = registrar.acceptMemberInvitation(invitation, account, password, now)

        val user = assertNotNull(users.findById(member.userId))
        assertEquals(account.loginId, user.loginId)
        assertFalse(user.systemAdmin)
        assertFalse(user.mustChangePassword)
        assertEquals(acme, member.tenantId)
        assertEquals(MemberRole.MEMBER, member.role)
        assertEquals(InvitationStatus.ACTIVE, invitation.status)
    }

    @Test
    fun `구성원 초대 하나로 여러 사람이 가입할 수 있다`() {
        val invitation = memberInvitation()

        registrar.acceptMemberInvitation(invitation, account, password, now)
        registrar.acceptMemberInvitation(
            invitation, NewAccount(LoginId("other"), "다른 사람", Email("other@example.com")), password, now,
        )

        assertEquals(2, members.members.size)
    }

    @Test
    fun `이미 쓰이고 있는 로그인 ID나 이메일로는 가입할 수 없다`() {
        val invitation = memberInvitation()
        registrar.acceptMemberInvitation(invitation, account, password, now)

        assertFailsWith<LoginIdAlreadyUsedException> {
            registrar.acceptMemberInvitation(invitation, account.copy(email = Email("new@example.com")), password, now)
        }
        assertFailsWith<EmailAlreadyUsedException> {
            registrar.acceptMemberInvitation(invitation, account.copy(loginId = LoginId("newid")), password, now)
        }
        assertEquals(1, users.users.size)
    }

    @Test
    fun `수락할 수 없는 초대로는 가입할 수 없다`() {
        val revoked = memberInvitation().also { it.revoke(systemAdmin) }
        val expired = Invitation.forMember(systemAdmin, acme, InvitationToken("e"), now.plusSeconds(60), now)

        assertFailsWith<InvitationRevokedException> { registrar.acceptMemberInvitation(revoked, account, password, now) }
        assertFailsWith<InvitationExpiredException> {
            registrar.acceptMemberInvitation(expired, account, password, now.plusSeconds(60))
        }
        assertNothingCreated()
    }

    @Test
    fun `tenant 생성 초대로는 구성원으로 가입할 수 없고 그 반대도 안 된다`() {
        assertFailsWith<InvitationKindMismatchException> {
            registrar.acceptMemberInvitation(tenantInvitation(), account, password, now)
        }
        assertFailsWith<InvitationKindMismatchException> {
            registrar.acceptTenantCreationInvitation(memberInvitation(), account, password, TenantId("newco"), "뉴코", paris, now)
        }
        assertNothingCreated()
    }

    @Test
    fun `tenant 생성 초대를 수락하면 tenant와 그 관리자가 함께 만들어지고 초대는 쓰인 것이 된다`() {
        val invitation = tenantInvitation()

        val member = registrar.acceptTenantCreationInvitation(invitation, account, password, TenantId("newco"), "뉴코", paris, now)

        assertEquals("뉴코", tenants.created[TenantId("newco")])
        assertEquals(paris, tenants.timezones[TenantId("newco")])
        assertEquals(TenantId("newco"), member.tenantId)
        assertEquals(MemberRole.ADMIN, member.role)
        assertNotNull(users.findById(member.userId))
        assertEquals(InvitationStatus.USED, invitation.status)
        assertFailsWith<InvitationAlreadyUsedException> {
            registrar.acceptTenantCreationInvitation(
                invitation, NewAccount(LoginId("other"), "다른 사람", Email("other@example.com")), password,
                TenantId("another"), "어나더", paris, now,
            )
        }
    }

    @Test
    fun `tenant 생성에 실패하면 계정이 만들어지지 않고 초대도 그대로 남는다`() {
        val invitation = tenantInvitation()
        tenants.create(TenantId("newco"), "먼저 만든 곳", paris)

        assertFailsWith<TenantAlreadyExists> {
            registrar.acceptTenantCreationInvitation(invitation, account, password, TenantId("newco"), "뉴코", paris, now)
        }
        assertFailsWith<InvalidValueException> {
            registrar.acceptTenantCreationInvitation(invitation, account, "weak", TenantId("another"), "어나더", paris, now)
        }

        assertTrue(users.users.isEmpty())
        assertTrue(members.members.isEmpty())
        assertEquals(setOf(TenantId("newco")), tenants.created.keys)
        assertEquals(InvitationStatus.ACTIVE, invitation.status)
    }

    @Test
    fun `전체 관리자가 tenant를 직접 만들면 첫 관리자는 임시 비밀번호를 받고 변경이 강제된다`() {
        val provisioned = registrar.createTenantWithAdmin(systemAdmin, TenantId("newco"), "뉴코", paris, account)

        assertEquals("뉴코", tenants.created[TenantId("newco")])
        assertEquals(paris, tenants.timezones[TenantId("newco")])
        assertEquals(FakeTemporaryPasswordGenerator.VALUE, provisioned.temporaryPassword)
        assertTrue(provisioned.user.mustChangePassword)
        assertFalse(provisioned.user.systemAdmin)
        assertEquals(
            PasswordCheckResult.MATCHED,
            provisioned.user.checkPassword(provisioned.temporaryPassword, FakePasswordHasher),
        )
        val member = assertNotNull(provisioned.member)
        assertEquals(MemberRole.ADMIN, member.role)
        assertEquals(TenantId("newco"), member.tenantId)
        assertEquals(provisioned.user.id, member.userId)
    }

    @Test
    fun `tenant 직접 생성과 전체 관리자 계정 생성은 전체 관리자만 할 수 있다`() {
        assertFailsWith<PermissionDeniedException> {
            registrar.createTenantWithAdmin(tenantAdmin, TenantId("newco"), "뉴코", paris, account)
        }
        assertFailsWith<PermissionDeniedException> { registrar.createSystemAdmin(tenantAdmin, account) }
        assertNothingCreated()
    }

    @Test
    fun `추가 전체 관리자는 tenant에 속하지 않고 임시 비밀번호를 받는다`() {
        val provisioned = registrar.createSystemAdmin(systemAdmin, account)

        assertTrue(provisioned.user.systemAdmin)
        assertTrue(provisioned.user.mustChangePassword)
        assertNull(provisioned.member)
        assertTrue(members.members.isEmpty())
        assertFailsWith<LoginIdAlreadyUsedException> { registrar.createSystemAdmin(systemAdmin, account) }
    }
}
