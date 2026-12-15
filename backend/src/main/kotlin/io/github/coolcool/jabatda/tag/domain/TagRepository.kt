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
}
