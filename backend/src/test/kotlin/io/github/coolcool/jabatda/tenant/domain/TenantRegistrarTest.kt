package io.github.coolcool.jabatda.tenant.domain

import io.github.coolcool.jabatda.common.domain.TenantId
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class FakeTenantRepository : TenantRepository {
    val tenants = mutableMapOf<TenantId, Tenant>()

    override fun findById(id: TenantId): Tenant? = tenants[id]
    override fun existsById(id: TenantId): Boolean = id in tenants
    override fun save(tenant: Tenant): Tenant = tenant.also { tenants[it.id] = it }
    override fun delete(tenant: Tenant) {
        tenants.remove(tenant.id)
    }

    override fun findAll(): List<Tenant> = tenants.values.sortedBy { it.id.value }
}

class TenantRegistrarTest {

    private val repository = FakeTenantRepository()
    private val registrar = TenantRegistrar(repository)

    @Test
    fun `tenant를 만들어 저장한다`() {
        val tenant = registrar.register(TenantId("acme"), "에이크미")

        assertEquals(tenant, repository.findById(TenantId("acme")))
    }

    @Test
    fun `고른 시간대로 만든다`() {
        val tenant = registrar.register(TenantId("acme"), "에이크미", ZoneId.of("Europe/Paris"))

        assertEquals(ZoneId.of("Europe/Paris"), tenant.timezone)
    }

    @Test
    fun `이미 쓰이고 있는 id로는 만들 수 없다`() {
        registrar.register(TenantId("acme"), "에이크미")

        assertFailsWith<TenantIdAlreadyUsedException> { registrar.register(TenantId("acme"), "다른 이름") }
        assertEquals("에이크미", repository.findById(TenantId("acme"))?.name)
    }
}
