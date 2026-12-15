package io.github.coolcool.jabatda.member.domain

import io.github.coolcool.jabatda.common.domain.Actor
import io.github.coolcool.jabatda.common.domain.MemberRole
import io.github.coolcool.jabatda.common.domain.PermissionDeniedException
import io.github.coolcool.jabatda.common.domain.TenantId
import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AccountAdministrationTest {

    private val now = Instant.parse("2026-12-12T00:00:00Z")
    private val acme = TenantId("acme")
    private val other = TenantId("other")
    private val password = "passw0rd!"

    private val users = FakeUserRepository()
    private val members = FakeMemberRepository()
    private val tokens = FakeRefreshTokenRepository()
    private val administration = AccountAdministration(
        users, members, tokens, PasswordService(tokens, FakePasswordHasher), FakePasswordHasher, FakeTemporaryPasswordGenerator,
    )

    private val root = users.save(User.initialSystemAdmin(password, FakePasswordHasher))
    private val secondRoot = users.save(
        User.createWithTemporaryPassword(
            LoginId("second.root"), "둘째", Email("second@example.com"), password, FakePasswordHasher, systemAdmin = true,
        ),
    )
    private val acmeAdmin = join("acme.admin", acme, MemberRole.ADMIN)
    private val acmeMember = join("acme.member", acme, MemberRole.MEMBER)
    private val otherAdmin = join("other.admin", other, MemberRole.ADMIN)

    private fun join(loginId: String, tenantId: TenantId, role: MemberRole): Pair<User, Member> {
        val user = users.save(User.signUp(LoginId(loginId), loginId, Email("$loginId@example.com"), password, FakePasswordHasher))
        tokens.save(RefreshToken.issue(user.id, "token-of-$loginId", now, Duration.ofDays(14)))
        return user to members.save(Member(tenantId, user.id, role))
    }

    private fun actorOf(user: User): Actor {
        val member = members.findByUserId(user.id)
        return if (member == null) Actor.SystemAdmin(user.id) else Actor.TenantMember(user.id, member.tenantId, member.id, member.role)
    }

    // 역할 변경

    @Test
    fun `tenant 관리자는 자기 tenant 구성원의 역할을 바꿀 수 있다`() {
        administration.changeRole(actorOf(acmeAdmin.first), acmeMember.second, MemberRole.ADMIN)

        assertEquals(MemberRole.ADMIN, acmeMember.second.role)
    }

    @Test
    fun `일반 사용자와 다른 tenant의 관리자는 역할을 바꿀 수 없다`() {
        assertFailsWith<PermissionDeniedException> {
            administration.changeRole(actorOf(acmeMember.first), acmeMember.second, MemberRole.ADMIN)
        }
        assertFailsWith<PermissionDeniedException> {
            administration.changeRole(actorOf(otherAdmin.first), acmeMember.second, MemberRole.ADMIN)
        }
        assertEquals(MemberRole.MEMBER, acmeMember.second.role)
    }

    @Test
    fun `마지막 관리자의 역할은 전체 관리자도 바꿀 수 없다`() {
        assertFailsWith<LastAdminException> {
            administration.changeRole(actorOf(root), acmeAdmin.second, MemberRole.MEMBER)
        }
        assertEquals(MemberRole.ADMIN, acmeAdmin.second.role)
    }

    @Test
    fun `관리자가 둘 이상이면 관리자의 역할을 바꿀 수 있다`() {
        administration.changeRole(actorOf(acmeAdmin.first), acmeMember.second, MemberRole.ADMIN)

        administration.changeRole(actorOf(acmeMember.first), acmeAdmin.second, MemberRole.MEMBER)

        assertEquals(MemberRole.MEMBER, acmeAdmin.second.role)
    }

    // 비밀번호 초기화

    @Test
    fun `tenant 관리자가 자기 tenant 구성원의 비밀번호를 초기화하면 임시 비밀번호가 나오고 로그인이 모두 끊긴다`() {
        val (target) = acmeMember
        repeat(6) { target.checkPassword("wrong", FakePasswordHasher) }

        val temporary = administration.resetPassword(actorOf(acmeAdmin.first), target)

        assertEquals(FakeTemporaryPasswordGenerator.VALUE, temporary)
        assertEquals(UserStatus.ACTIVE, target.status)
        assertTrue(target.mustChangePassword)
        assertEquals(PasswordCheckResult.MATCHED, target.checkPassword(temporary, FakePasswordHasher))
        assertTrue(tokens.tokensOf(target.id).isEmpty())
        assertEquals(1, tokens.tokensOf(acmeAdmin.first.id).size)
    }

    @Test
    fun `tenant 관리자는 다른 tenant의 구성원이나 전체 관리자의 비밀번호를 초기화할 수 없다`() {
        val admin = actorOf(acmeAdmin.first)

        assertFailsWith<PermissionDeniedException> { administration.resetPassword(admin, otherAdmin.first) }
        assertFailsWith<PermissionDeniedException> { administration.resetPassword(admin, secondRoot) }
        assertFailsWith<PermissionDeniedException> {
            administration.resetPassword(actorOf(acmeMember.first), acmeMember.first)
        }
    }

    @Test
    fun `전체 관리자는 모든 사용자의 비밀번호를 초기화할 수 있다`() {
        administration.resetPassword(actorOf(root), otherAdmin.first)
        administration.resetPassword(actorOf(root), secondRoot)

        assertTrue(otherAdmin.first.mustChangePassword)
        assertTrue(secondRoot.mustChangePassword)
    }

    // 계정 삭제

    @Test
    fun `tenant 관리자가 자기 tenant 구성원의 계정을 삭제하면 구성원 정보와 갱신 토큰도 삭제된다`() {
        val (target, member) = acmeMember

        administration.delete(actorOf(acmeAdmin.first), target)

        assertNull(users.findById(target.id))
        assertNull(members.findById(member.id))
        assertTrue(tokens.tokensOf(target.id).isEmpty())
        assertNotNull(users.findById(acmeAdmin.first.id))
    }

    @Test
    fun `tenant 관리자는 다른 tenant의 구성원이나 전체 관리자의 계정을 삭제할 수 없다`() {
        val admin = actorOf(acmeAdmin.first)

        assertFailsWith<PermissionDeniedException> { administration.delete(admin, otherAdmin.first) }
        assertFailsWith<PermissionDeniedException> { administration.delete(admin, secondRoot) }
        assertFailsWith<PermissionDeniedException> { administration.delete(actorOf(acmeMember.first), acmeAdmin.first) }
    }

    @Test
    fun `최초 전체 관리자는 누구도 삭제할 수 없다`() {
        assertFailsWith<UserNotDeletableException> { administration.delete(actorOf(secondRoot), root) }
        assertNotNull(users.findById(root.id))
    }

    @Test
    fun `전체 관리자는 다른 전체 관리자와 모든 tenant의 구성원을 삭제할 수 있다`() {
        administration.delete(actorOf(root), secondRoot)
        administration.delete(actorOf(root), acmeMember.first)

        assertNull(users.findById(secondRoot.id))
        assertNull(users.findById(acmeMember.first.id))
    }

    @Test
    fun `관리자는 자기 계정을 스스로 삭제할 수 없다`() {
        administration.changeRole(actorOf(acmeAdmin.first), acmeMember.second, MemberRole.ADMIN)

        assertFailsWith<PermissionDeniedException> { administration.delete(actorOf(acmeAdmin.first), acmeAdmin.first) }
        assertFailsWith<PermissionDeniedException> { administration.delete(actorOf(secondRoot), secondRoot) }
    }

    @Test
    fun `tenant의 마지막 관리자는 삭제할 수 없고 관리자가 더 있으면 삭제할 수 있다`() {
        assertFailsWith<LastAdminException> { administration.delete(actorOf(root), acmeAdmin.first) }
        assertNotNull(users.findById(acmeAdmin.first.id))

        administration.changeRole(actorOf(root), acmeMember.second, MemberRole.ADMIN)
        administration.delete(actorOf(acmeMember.first), acmeAdmin.first)

        assertNull(users.findById(acmeAdmin.first.id))
    }

    // 탈퇴

    @Test
    fun `일반 사용자는 비밀번호가 맞으면 탈퇴할 수 있다`() {
        val (user, member) = acmeMember

        assertEquals(PasswordCheckResult.MATCHED, administration.withdraw(actorOf(user), user, password))

        assertNull(users.findById(user.id))
        assertNull(members.findById(member.id))
        assertTrue(tokens.tokensOf(user.id).isEmpty())
    }

    @Test
    fun `탈퇴할 때 비밀번호가 틀리면 삭제되지 않고 틀린 횟수에 들어간다`() {
        val (user) = acmeMember

        assertEquals(PasswordCheckResult.MISMATCHED, administration.withdraw(actorOf(user), user, "wrong"))

        assertNotNull(users.findById(user.id))
        assertEquals(1, user.failedLoginCount)
    }

    @Test
    fun `탈퇴에서 6번째로 틀리면 계정이 잠기고 로그인이 모두 끊긴다`() {
        val (user) = acmeMember
        val actor = actorOf(user)
        repeat(5) { administration.withdraw(actor, user, "wrong") }

        assertEquals(PasswordCheckResult.LOCKED, administration.withdraw(actor, user, "wrong"))

        assertNotNull(users.findById(user.id))
        assertTrue(user.isLocked)
        assertTrue(tokens.tokensOf(user.id).isEmpty())
    }

    @Test
    fun `tenant 관리자와 전체 관리자는 탈퇴할 수 없고 남의 계정으로 탈퇴할 수도 없다`() {
        assertFailsWith<PermissionDeniedException> {
            administration.withdraw(actorOf(acmeAdmin.first), acmeAdmin.first, password)
        }
        assertFailsWith<PermissionDeniedException> { administration.withdraw(actorOf(secondRoot), secondRoot, password) }
        assertFailsWith<PermissionDeniedException> {
            administration.withdraw(actorOf(acmeMember.first), otherAdmin.first, password)
        }
    }
}
