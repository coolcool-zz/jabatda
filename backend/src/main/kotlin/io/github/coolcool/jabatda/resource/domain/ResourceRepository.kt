package io.github.coolcool.jabatda.resource.domain

import io.github.coolcool.jabatda.common.domain.TagId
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

    /**
     * [findById]와 같지만 그 자원을 트랜잭션이 끝날 때까지 잠근다.
     * 한 자원에 대한 예약과 자원 변경(비활성 전환, 삭제, 예약 설정 변경)이 동시에 들어와도
     * 한 번에 하나씩만 진행되게 하기 위해서다. 예약할 때와 자원을 바꿀 때 이 메서드로 읽는다.
     */
    fun findByIdForUpdate(id: ResourceId): Resource?

    /** 그 tenant의 자원 전부. 상태와 상관없이 표시 순서대로 돌려준다. */
    fun findAllByTenantId(tenantId: TenantId): List<Resource>

    /** 그 태그가 붙어 있는 자원 전부. */
    fun findAllByTagId(tagId: TagId): List<Resource>

    /** 그 tenant의 자원을 모두 지운다. */
    fun deleteAllByTenantId(tenantId: TenantId)
}
