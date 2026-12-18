package io.github.coolcool.jabatda.tag.infrastructure

import io.github.coolcool.jabatda.common.domain.TagId
import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.tag.domain.Tag

object TagMapper {
    fun toEntity(tag: Tag): TagJpaEntity =
        TagJpaEntity(
            id = tag.id.value.takeIf { it != 0L },
            tenantId = tag.tenantId.value,
            target = tag.target,
            name = tag.name,
            color = tag.color,
        )

    fun toDomain(entity: TagJpaEntity): Tag =
        Tag.restore(
            id = TagId(checkNotNull(entity.id) { "저장되지 않은 tag 행은 도메인 객체로 바꿀 수 없다." }),
            tenantId = TenantId(entity.tenantId),
            target = entity.target,
            name = entity.name,
            color = entity.color,
        )
}
