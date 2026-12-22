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

    @Test
    fun `초대로 가입한 사용자는 전체 관리자가 아니고 비밀번호를 바꿀 필요가 없다`() {
        val user = user()

        assertFalse(user.systemAdmin)
        assertFalse(user.mustChangePassword)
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
    fun `비밀번호를 여러 번 틀려도 계정은 잠기지 않고 맞는 비밀번호는 통과한다`() {
        val user = user()

        repeat(10) { assertFalse(user.checkPassword("wrong", hasher)) }

        assertTrue(user.checkPassword(password, hasher))
    }

    @Test
    fun `현재 비밀번호가 맞으면 비밀번호가 바뀌고 변경 강제가 풀린다`() {
        val user = User.createWithTemporaryPassword(
            LoginId("jiin.oh"), "지인", Email("jiin@example.com"), "temp1234!", hasher, systemAdmin = false,
        )

        assertTrue(user.changePassword("temp1234!", "newpass1!", hasher))
        assertFalse(user.mustChangePassword)
        assertTrue(user.checkPassword("newpass1!", hasher))
    }

    @Test
    fun `현재 비밀번호가 틀리면 바뀌지 않는다`() {
        val user = user()

        assertFalse(user.changePassword("wrong", "newpass1!", hasher))
        assertEquals(PasswordHash("hashed:$password"), user.password)
    }

    @Test
    fun `새 비밀번호가 규칙에 맞지 않으면 바뀌지 않는다`() {
        val user = user()

        assertFailsWith<InvalidValueException> { user.changePassword(password, "jiin.oh", hasher) }
        assertEquals(PasswordHash("hashed:$password"), user.password)
    }

    @Test
    fun `비밀번호를 초기화하면 임시 비밀번호로 바뀌고 변경이 강제된다`() {
        val user = user()

        user.resetPassword("temp1234!", hasher)

        assertTrue(user.mustChangePassword)
        assertTrue(user.checkPassword("temp1234!", hasher))
        assertFalse(user.checkPassword(password, hasher))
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
}
