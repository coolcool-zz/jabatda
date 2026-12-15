package io.github.coolcool.jabatda.member.domain

import io.github.coolcool.jabatda.common.domain.InvalidValueException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UserTest {

    private val hasher = FakePasswordHasher
    private val password = "passw0rd!"

    private fun user(): User = User.signUp(LoginId("jiin.oh"), "지인", Email("jiin@example.com"), password, hasher)

    private fun User.failTimes(times: Int): PasswordCheckResult {
        var last = PasswordCheckResult.MATCHED
        repeat(times) { last = checkPassword("wrong", hasher) }
        return last
    }

    @Test
    fun `초대로 가입한 사용자는 전체 관리자가 아니고 비밀번호를 바꿀 필요가 없다`() {
        val user = user()

        assertFalse(user.systemAdmin)
        assertFalse(user.mustChangePassword)
        assertEquals(UserStatus.ACTIVE, user.status)
        assertEquals(0, user.failedLoginCount)
        assertEquals(PasswordHash("hashed:$password"), user.password)
    }

    @Test
    fun `가입할 때 비밀번호 규칙을 검증한다`() {
        assertFailsWith<InvalidValueException> {
            User.signUp(LoginId("jiin.oh"), "지인", Email("jiin@example.com"), "short1!", hasher)
        }
        assertFailsWith<InvalidValueException> {
            User.signUp(LoginId("abcd-1234"), "지인", Email("jiin@example.com"), "abcd-1234", hasher)
        }
    }

    @Test
    fun `임시 비밀번호로 만든 사용자는 비밀번호를 바꿔야 한다`() {
        val user = User.createWithTemporaryPassword(
            LoginId("new.admin"), "관리자", Email("admin@example.com"), "temp1234!", hasher, systemAdmin = true,
        )

        assertTrue(user.systemAdmin)
        assertTrue(user.mustChangePassword)
    }

    @Test
    fun `비밀번호가 맞으면 틀린 횟수가 0으로 돌아간다`() {
        val user = user()
        user.failTimes(3)
        assertEquals(3, user.failedLoginCount)

        assertEquals(PasswordCheckResult.MATCHED, user.checkPassword(password, hasher))
        assertEquals(0, user.failedLoginCount)
    }

    @Test
    fun `연속 5번까지 틀려도 잠기지 않고 6번째에 잠긴다`() {
        val user = user()

        assertEquals(PasswordCheckResult.MISMATCHED, user.failTimes(5))
        assertEquals(UserStatus.ACTIVE, user.status)

        assertEquals(PasswordCheckResult.LOCKED, user.checkPassword("wrong", hasher))
        assertEquals(UserStatus.LOCKED, user.status)
    }

    @Test
    fun `잠긴 계정은 비밀번호가 맞아도 통과하지 못한다`() {
        val user = user()
        user.failTimes(6)

        assertEquals(PasswordCheckResult.LOCKED, user.checkPassword(password, hasher))
        assertEquals(UserStatus.LOCKED, user.status)
    }

    @Test
    fun `현재 비밀번호가 맞으면 비밀번호가 바뀌고 변경 강제가 풀린다`() {
        val user = User.createWithTemporaryPassword(
            LoginId("jiin.oh"), "지인", Email("jiin@example.com"), "temp1234!", hasher, systemAdmin = false,
        )

        assertEquals(PasswordCheckResult.MATCHED, user.changePassword("temp1234!", "newpass1!", hasher))
        assertFalse(user.mustChangePassword)
        assertEquals(PasswordCheckResult.MATCHED, user.checkPassword("newpass1!", hasher))
    }

    @Test
    fun `현재 비밀번호가 틀리면 바뀌지 않고 틀린 횟수에 들어간다`() {
        val user = user()

        assertEquals(PasswordCheckResult.MISMATCHED, user.changePassword("wrong", "newpass1!", hasher))
        assertEquals(1, user.failedLoginCount)
        assertEquals(PasswordHash("hashed:$password"), user.password)
    }

    @Test
    fun `비밀번호 변경에서 틀린 것도 6번째면 잠긴다`() {
        val user = user()
        user.failTimes(5)

        assertEquals(PasswordCheckResult.LOCKED, user.changePassword("wrong", "newpass1!", hasher))
        assertTrue(user.isLocked)
    }

    @Test
    fun `새 비밀번호가 규칙에 맞지 않으면 바뀌지 않는다`() {
        val user = user()

        assertFailsWith<InvalidValueException> { user.changePassword(password, "jiin.oh", hasher) }
        assertEquals(PasswordHash("hashed:$password"), user.password)
    }

    @Test
    fun `비밀번호를 초기화하면 잠금이 풀리고 횟수가 0이 되며 변경이 강제된다`() {
        val user = user()
        user.failTimes(6)

        user.resetPassword("temp1234!", hasher)

        assertEquals(UserStatus.ACTIVE, user.status)
        assertEquals(0, user.failedLoginCount)
        assertTrue(user.mustChangePassword)
        assertEquals(PasswordCheckResult.MATCHED, user.checkPassword("temp1234!", hasher))
    }

    @Test
    fun `최초 전체 관리자는 로그인 ID가 고정이고 삭제할 수 없다`() {
        val admin = User.initialSystemAdmin(password, hasher)

        assertEquals(LoginId("jabatda_admin"), admin.loginId)
        assertEquals("전체 관리자", admin.name)
        assertEquals(Email("jabatda_admin@jabatda.invalid"), admin.email)
        assertTrue(admin.systemAdmin)
        assertTrue(admin.isInitialSystemAdmin)
        assertFailsWith<UserNotDeletableException> { admin.requireDeletable() }
    }

    @Test
    fun `최초 전체 관리자가 아닌 계정은 삭제할 수 있다`() {
        user().requireDeletable()
        User.createWithTemporaryPassword(
            LoginId("other.admin"), "관리자", Email("admin@example.com"), "temp1234!", hasher, systemAdmin = true,
        ).requireDeletable()
    }

    @Test
    fun `최초 전체 관리자가 잠겨 있지 않으면 재기동해도 비밀번호를 덮어쓰지 않는다`() {
        val admin = User.initialSystemAdmin(password, hasher)
        admin.failTimes(2)

        assertFalse(admin.recoverInitialSystemAdminIfLocked("envpass1!", hasher))
        assertEquals(PasswordHash("hashed:$password"), admin.password)
        assertEquals(2, admin.failedLoginCount)
    }

    @Test
    fun `최초 전체 관리자가 잠겨 있으면 주어진 비밀번호로 되살린다`() {
        val admin = User.initialSystemAdmin(password, hasher)
        admin.failTimes(6)

        assertTrue(admin.recoverInitialSystemAdminIfLocked("envpass1!", hasher))
        assertEquals(UserStatus.ACTIVE, admin.status)
        assertEquals(0, admin.failedLoginCount)
        assertEquals(PasswordCheckResult.MATCHED, admin.checkPassword("envpass1!", hasher))
    }
}
