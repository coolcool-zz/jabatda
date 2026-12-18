package io.github.coolcool.jabatda.reservation.infrastructure

import io.github.coolcool.jabatda.common.domain.MemberId
import io.github.coolcool.jabatda.common.domain.ReservationId
import io.github.coolcool.jabatda.common.domain.ResourceId
import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.reservation.domain.Reservation
import io.github.coolcool.jabatda.reservation.domain.TimeSlot

object ReservationMapper {
    fun toEntity(reservation: Reservation): ReservationJpaEntity =
        ReservationJpaEntity(
            id = reservation.id.value.takeIf { it != 0L },
            tenantId = reservation.tenantId.value,
            resourceId = reservation.resourceId.value,
            memberId = reservation.memberId.value,
            startAt = reservation.timeSlot.start,
            endAt = reservation.timeSlot.end,
            memo = reservation.memo,
        )

    fun toDomain(entity: ReservationJpaEntity): Reservation =
        Reservation.restore(
            id = ReservationId(checkNotNull(entity.id) { "저장되지 않은 reservation 행은 도메인 객체로 바꿀 수 없다." }),
            tenantId = TenantId(entity.tenantId),
            resourceId = ResourceId(entity.resourceId),
            memberId = MemberId(entity.memberId),
            timeSlot = TimeSlot(entity.startAt, entity.endAt),
            memo = entity.memo,
        )
}
