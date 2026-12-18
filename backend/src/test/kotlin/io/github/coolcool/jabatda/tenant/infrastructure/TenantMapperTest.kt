package io.github.coolcool.jabatda.tenant.infrastructure

import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.tenant.domain.Tenant
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals

class TenantMapperTest {
    @Test
    fun `도메인 객체를 엔티티로 바꿨다가 되돌리면 모든 값이 그대로다`() {
        val tenant = Tenant(TenantId("acme"), "에이크미", ZoneId.of("America/New_York"))

        val entity = TenantMapper.toEntity(tenant)
        val restored = TenantMapper.toDomain(entity)

        assertEquals("acme", entity.id)
        assertEquals("에이크미", entity.name)
        assertEquals("America/New_York", entity.timezone)
        assertEquals(tenant.id, restored.id)
        assertEquals(tenant.name, restored.name)
        assertEquals(tenant.timezone, restored.timezone)
    }
}
