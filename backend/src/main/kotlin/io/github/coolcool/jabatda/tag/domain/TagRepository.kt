package io.github.coolcool.jabatda.tag.domain

import io.github.coolcool.jabatda.common.domain.TagId
import io.github.coolcool.jabatda.common.domain.TagTarget
import io.github.coolcool.jabatda.common.domain.TenantId

interface TagRepository {
    /** 없으면 `null`. */
    fun findById(id: TagId): Tag?

    /** 이름은 저장된 값과 정확히 같은지로 비교한다. */
    fun existsByTenantIdAndTargetAndName(tenantId: TenantId, target: TagTarget, name: String): Boolean

    /** 저장하고, ID가 발급된 객체를 돌려준다. */
    fun save(tag: Tag): Tag

    fun delete(tag: Tag)

    /** 그 tenant에서 용도가 [target]인 태그 전부. 만든 순서다. */
    fun findAllByTenantIdAndTarget(tenantId: TenantId, target: TagTarget): List<Tag>

    /** [ids]에 해당하는 태그. 없는 ID는 건너뛴다. */
    fun findAllByIds(ids: Collection<TagId>): List<Tag>

    /** 그 tenant의 태그를 모두 지운다. */
    fun deleteAllByTenantId(tenantId: TenantId)
}
