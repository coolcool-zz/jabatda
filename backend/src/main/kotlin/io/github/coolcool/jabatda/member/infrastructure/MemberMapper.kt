package io.github.coolcool.jabatda.member.infrastructure

import io.github.coolcool.jabatda.common.domain.MemberId
import io.github.coolcool.jabatda.common.domain.TagId
import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.common.domain.UserId
import io.github.coolcool.jabatda.member.domain.Member

object MemberMapper {
    fun toEntity(member: Member): MemberJpaEntity =
        MemberJpaEntity(
            id = member.id.value.takeIf { it != 0L },
            tenantId = member.tenantId.value,
            userId = member.userId.value,
            role = member.role,
            tagIds = member.tagIds.mapTo(mutableSetOf()) { it.value },
        )

    fun toDomain(entity: MemberJpaEntity): Member =
        Member.restore(
            id = MemberId(checkNotNull(entity.id) { "저장되지 않은 member 행은 도메인 객체로 바꿀 수 없다." }),
            tenantId = TenantId(entity.tenantId),
            userId = UserId(entity.userId),
            role = entity.role,
            tagIds = entity.tagIds.mapTo(mutableSetOf()) { TagId(it) },
        )
}
