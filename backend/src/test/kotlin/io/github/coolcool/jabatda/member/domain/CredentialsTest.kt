package io.github.coolcool.jabatda.member.domain

import io.github.coolcool.jabatda.common.domain.InvalidValueException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class CredentialsTest {

    private val loginId = LoginId("jiin.oh")

    @Test
    fun `로그인 ID는 4~20자이고 소문자로 시작하며 소문자, 숫자, 점, 밑줄, 하이픈만 쓴다`() {
        listOf("user", "u123", "a.b_c-d", "a".repeat(20)).forEach { assertEquals(it, LoginId(it).value) }
        listOf("usr", "a".repeat(21), "1user", ".user", "user name", "user@x").forEach {
            assertFailsWith<InvalidValueException>(it) { LoginId(it) }
        }
    }

    @Test
    fun `로그인 ID의 대문자는 소문자로 바꾸지 않고 거절한다`() {
        assertFailsWith<InvalidValueException> { LoginId("User") }
        assertFailsWith<InvalidValueException> { LoginId("userName") }
    }

    @Test
    fun `이메일 형식을 검증한다`() {
        assertEquals("a@b.co", Email("a@b.co").value)
        listOf("", "a", "a@b", "@b.co", "a b@c.co", "a@b@c.co").forEach {
            assertFailsWith<InvalidValueException>(it) { Email(it) }
        }
    }

    @Test
    fun `비밀번호는 8자 이상 64자 이하다`() {
        assertEquals("abcd12!@", RawPassword.of("abcd12!@", loginId).value)
        assertEquals(64, RawPassword.of("a1!" + "x".repeat(61), loginId).value.length)
        assertFailsWith<InvalidValueException> { RawPassword.of("abc12!@", loginId) }
        assertFailsWith<InvalidValueException> { RawPassword.of("a1!" + "x".repeat(62), loginId) }
    }

    @Test
    fun `비밀번호는 영문, 숫자, 특수문자를 모두 포함해야 한다`() {
        listOf("abcdefgh!", "12345678!", "abcd1234", "한글비밀번호12!").forEach {
            assertFailsWith<InvalidValueException>(it) { RawPassword.of(it, loginId) }
        }
    }

    @Test
    fun `비밀번호는 로그인 ID와 같을 수 없다`() {
        val id = LoginId("abcd-1234")

        assertFailsWith<InvalidValueException> { RawPassword.of("abcd-1234", id) }
    }

    @Test
    fun `비밀번호는 문자열로 바꿔도 값이 드러나지 않는다`() {
        assertFalse(RawPassword.of("abcd12!@", loginId).toString().contains("abcd12!@"))
        assertFalse(PasswordHash("some-hash").toString().contains("some-hash"))
    }
}
