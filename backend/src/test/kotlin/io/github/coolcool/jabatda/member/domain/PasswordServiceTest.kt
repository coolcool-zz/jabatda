package io.github.coolcool.jabatda.member.domain

import io.github.coolcool.jabatda.common.domain.UserId
import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PasswordServiceTest {

    private val now = Instant.parse("2026-12-12T00:00:00Z")
    private val password = "passw0rd!"

    private val users = FakeUserRepository()
    private val tokens = FakeRefreshTokenRepository()
    private val service = PasswordService(tokens, FakePasswordHasher)

    private val user = users.save(User.signUp(LoginId("jiin.oh"), "지인", Email("jiin@example.com"), password, FakePasswordHasher))
    private val phone = issue(user.id, "phone")
    private val laptop = issue(user.id, "laptop")
    private val someoneElse = issue(UserId(999), "someone-else")

    private fun issue(userId: UserId, token: String): RefreshToken =
        tokens.save(RefreshToken.issue(userId, token, now, Duration.ofDays(14)))

    @Test
    fun `비밀번호를 확인하는 것만으로는 갱신 토큰이 지워지지 않는다`() {
        assertTrue(service.verify(user, password))
        repeat(10) { assertFalse(service.verify(user, "wrong")) }

        assertEquals(listOf("phone", "laptop"), tokens.tokensOf(user.id))
        assertTrue(service.verify(user, password))
    }

    @Test
    fun `비밀번호를 바꾸면 바꾼 기기의 갱신 토큰만 남는다`() {
        assertTrue(service.change(user, password, "newpass1!", laptop))

        assertEquals(listOf("laptop"), tokens.tokensOf(user.id))
        assertEquals(listOf("someone-else"), tokens.tokensOf(UserId(999)))
        assertTrue(user.checkPassword("newpass1!", FakePasswordHasher))
    }

    @Test
    fun `남길 갱신 토큰이 없거나 다른 사용자의 것이면 모두 지운다`() {
        service.change(user, password, "newpass1!", someoneElse)

        assertTrue(tokens.tokensOf(user.id).isEmpty())
        assertEquals(listOf("someone-else"), tokens.tokensOf(UserId(999)))
    }

    @Test
    fun `현재 비밀번호가 틀리면 바뀌지 않고 갱신 토큰도 그대로다`() {
        assertFalse(service.change(user, "wrong", "newpass1!", laptop))

        assertEquals(listOf("phone", "laptop"), tokens.tokensOf(user.id))
        assertTrue(user.checkPassword(password, FakePasswordHasher))
    }
}
