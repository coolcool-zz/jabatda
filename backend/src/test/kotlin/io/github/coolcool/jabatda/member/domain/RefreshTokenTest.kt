package io.github.coolcool.jabatda.member.domain

import io.github.coolcool.jabatda.common.domain.InvalidValueException
import io.github.coolcool.jabatda.common.domain.UserId
import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class RefreshTokenTest {

    private val now = Instant.parse("2026-12-12T00:00:00Z")
    private val validity = Duration.ofDays(14)

    @Test
    fun `만료 시각은 발급 시점에 수명을 더한 값이다`() {
        val token = RefreshToken.issue(UserId(1), "hash", now, validity)

        assertEquals(Instant.parse("2026-12-26T00:00:00Z"), token.expiresAt)
    }

    @Test
    fun `만료 시각 직전까지 쓸 수 있고 만료 시각부터는 쓸 수 없다`() {
        val token = RefreshToken.issue(UserId(1), "hash", now, validity)

        token.requireUsable(token.expiresAt.minusNanos(1))

        assertFailsWith<RefreshTokenExpiredException> { token.requireUsable(token.expiresAt) }
    }

    @Test
    fun `값이 비어 있거나 수명이 0 이하면 발급할 수 없다`() {
        assertFailsWith<InvalidValueException> { RefreshToken.issue(UserId(1), " ", now, validity) }
        assertFailsWith<InvalidValueException> { RefreshToken.issue(UserId(1), "hash", now, Duration.ZERO) }
    }
}
