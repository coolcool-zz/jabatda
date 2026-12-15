package io.github.coolcool.jabatda.resource.domain

import io.github.coolcool.jabatda.common.domain.ResourceId
import io.github.coolcool.jabatda.common.domain.TenantId

interface ResourceRepository {
    /** 없으면 `null`. 상태(`ACTIVE`, `INACTIVE`)와 상관없이 돌려준다. */
    fun findById(id: ResourceId): Resource?

    /** 그 tenant의 자원 가운데 가장 큰 표시 순서. 자원이 없으면 `null`. 상태와 상관없이 본다. */
    fun findMaxDisplayOrder(tenantId: TenantId): Int?

    /** 그 tenant의 자원 수. 상태와 상관없이 센다. */
    fun countByTenantId(tenantId: TenantId): Long

    /** 저장하고, ID가 발급된 객체를 돌려준다. */
    fun save(resource: Resource): Resource

    fun delete(resource: Resource)
}
