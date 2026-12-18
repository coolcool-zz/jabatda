package io.github.coolcool.jabatda.tenant.infrastructure

import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.tenant.domain.Tenant
import java.time.ZoneId

object TenantMapper {
    fun toEntity(tenant: Tenant): TenantJpaEntity =
        TenantJpaEntity(id = tenant.id.value, name = tenant.name, timezone = tenant.timezone.id)

    fun toDomain(entity: TenantJpaEntity): Tenant =
        Tenant(TenantId(entity.id), entity.name, ZoneId.of(entity.timezone))
}
