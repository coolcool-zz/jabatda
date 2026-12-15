package io.github.coolcool.jabatda.tenant.domain

import io.github.coolcool.jabatda.common.domain.InvalidValueException
import io.github.coolcool.jabatda.common.domain.TenantId
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class TenantTest {

    @Test
    fun `이름의 앞뒤 공백을 떼고 만든다`() {
        val tenant = Tenant(TenantId("acme"), "  에이크미  ")

        assertEquals("에이크미", tenant.name)
    }

    @Test
    fun `이름이 비어 있거나 너무 길면 만들 수 없다`() {
        assertFailsWith<InvalidValueException> { Tenant(TenantId("acme"), "   ") }
        assertFailsWith<InvalidValueException> { Tenant(TenantId("acme"), "가".repeat(Tenant.NAME_MAX_LENGTH + 1)) }
    }

    @Test
    fun `이름을 바꿀 수 있고 규칙에 맞지 않으면 바뀌지 않는다`() {
        val tenant = Tenant(TenantId("acme"), "에이크미")

        tenant.rename("새 이름")
        assertEquals("새 이름", tenant.name)

        assertFailsWith<InvalidValueException> { tenant.rename("") }
        assertEquals("새 이름", tenant.name)
    }

    @Test
    fun `시간대를 고르지 않으면 한국 시간이고 고르면 그 시간대다`() {
        assertEquals(ZoneId.of("Asia/Seoul"), Tenant(TenantId("acme"), "에이크미").timezone)
        assertEquals(
            ZoneId.of("America/New_York"),
            Tenant(TenantId("acme"), "에이크미", ZoneId.of("America/New_York")).timezone,
        )
    }

    @Test
    fun `시간대는 지역 이름만 받는다`() {
        assertFailsWith<InvalidValueException> { Tenant(TenantId("acme"), "에이크미", ZoneOffset.ofHours(9)) }
    }

    @Test
    fun `id가 같으면 같은 tenant다`() {
        assertEquals(Tenant(TenantId("acme"), "하나"), Tenant(TenantId("acme"), "둘"))
    }
}
