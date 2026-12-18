package io.github.coolcool.jabatda.tenant.domain

import io.github.coolcool.jabatda.common.domain.TenantId

interface TenantRepository {
    /** 없으면 `null`. */
    fun findById(id: TenantId): Tenant?

    fun existsById(id: TenantId): Boolean

    fun save(tenant: Tenant): Tenant

    fun delete(tenant: Tenant)

    /** 모든 tenant. ID 순이다. */
    fun findAll(): List<Tenant>
}
