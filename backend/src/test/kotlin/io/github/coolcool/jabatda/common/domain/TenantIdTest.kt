package io.github.coolcool.jabatda.common.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class TenantIdTest {

    @Test
    fun `형식에 맞는 값은 만들어진다`() {
        listOf("acme", "a123", "team.alpha_1-b", "a".repeat(20)).forEach {
            assertEquals(it, TenantId(it).value)
        }
    }

    @Test
    fun `형식에 맞지 않는 값은 거절한다`() {
        listOf("abc", "a".repeat(21), "1abc", "Acme", "acmE", "ac me", "acme!", "_acme", "").forEach {
            assertFailsWith<InvalidValueException>(it) { TenantId(it) }
        }
    }
}
