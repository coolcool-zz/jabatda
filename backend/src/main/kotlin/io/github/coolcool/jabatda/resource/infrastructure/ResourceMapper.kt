package io.github.coolcool.jabatda.resource.infrastructure

import io.github.coolcool.jabatda.common.domain.ReservationRule
import io.github.coolcool.jabatda.common.domain.ReservationRuleSchedule
import io.github.coolcool.jabatda.common.domain.ResourceId
import io.github.coolcool.jabatda.common.domain.ScheduledReservationRule
import io.github.coolcool.jabatda.common.domain.TagId
import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.resource.domain.Resource

object ResourceMapper {
    fun toEntity(resource: Resource): ResourceJpaEntity {
        val current = resource.schedule.current
        val next = resource.schedule.next
        return ResourceJpaEntity(
            id = resource.id.value.takeIf { it != 0L },
            tenantId = resource.tenantId.value,
            name = resource.name,
            description = resource.description,
            status = resource.status,
            displayOrder = resource.displayOrder,
            unitMinutes = current.unitMinutes,
            opensAt = current.opensAt,
            closesAt = current.closesAt,
            nextUnitMinutes = next?.rule?.unitMinutes,
            nextOpensAt = next?.rule?.opensAt,
            nextClosesAt = next?.rule?.closesAt,
            nextRuleFrom = next?.from,
            tagIds = resource.tagIds.mapTo(mutableSetOf()) { it.value },
        )
    }

    fun toDomain(entity: ResourceJpaEntity): Resource =
        Resource.restore(
            id = ResourceId(checkNotNull(entity.id) { "저장되지 않은 resource 행은 도메인 객체로 바꿀 수 없다." }),
            tenantId = TenantId(entity.tenantId),
            name = entity.name,
            description = entity.description,
            status = entity.status,
            displayOrder = entity.displayOrder,
            schedule = ReservationRuleSchedule(
                current = ReservationRule(entity.unitMinutes, entity.opensAt, entity.closesAt),
                next = nextRuleOf(entity),
            ),
            tagIds = entity.tagIds.mapTo(mutableSetOf()) { TagId(it) },
        )

    /** 바꾸기로 해 둔 설정. 적용 시작일이 없으면 없는 것이고, 있으면 나머지 세 값도 있어야 한다. */
    private fun nextRuleOf(entity: ResourceJpaEntity): ScheduledReservationRule? {
        val from = entity.nextRuleFrom ?: return null
        val incomplete = { "resource ${entity.id}의 바꾸기로 해 둔 예약 설정이 일부만 저장되어 있다." }
        return ScheduledReservationRule(
            rule = ReservationRule(
                unitMinutes = checkNotNull(entity.nextUnitMinutes, incomplete),
                opensAt = checkNotNull(entity.nextOpensAt, incomplete),
                closesAt = checkNotNull(entity.nextClosesAt, incomplete),
            ),
            from = from,
        )
    }
}
