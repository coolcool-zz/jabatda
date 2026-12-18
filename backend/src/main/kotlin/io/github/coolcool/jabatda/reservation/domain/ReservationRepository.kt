package io.github.coolcool.jabatda.reservation.domain

import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.common.domain.MemberId
import io.github.coolcool.jabatda.common.domain.ReservationId
import io.github.coolcool.jabatda.common.domain.ResourceId
import java.time.Instant

interface ReservationRepository {
    /** 없으면 `null`. */
    fun findById(id: ReservationId): Reservation?

    /**
     * 그 자원에 [timeSlot]과 겹치는 예약이 있는가. 겹침의 기준은 [TimeSlot.overlaps]와 같다.
     * 시작 시각은 포함하고 끝 시각은 포함하지 않으므로, 맞닿은 예약(끝과 시작이 같은 경우)은 겹치지 않는다.
     */
    fun existsOverlapping(resourceId: ResourceId, timeSlot: TimeSlot): Boolean

    /** 그 자원에 잡혀 있는 예약의 수. 지난 예약도 센다. */
    fun countByResourceId(resourceId: ResourceId): Long

    /** 그 자원의 예약 가운데 끝 시각이 [instant]보다 뒤인 것. [instant]에 딱 끝나는 예약은 들어가지 않는다. */
    fun findAllByResourceIdEndingAfter(resourceId: ResourceId, instant: Instant): List<Reservation>

    /** 저장하고, ID가 발급된 객체를 돌려준다. */
    fun save(reservation: Reservation): Reservation

    fun delete(reservation: Reservation)

    /** 그 자원의 예약을 모두 지운다. 지난 예약도 지운다. */
    fun deleteAllByResourceId(resourceId: ResourceId)

    /** 그 구성원이 한 예약을 모두 지운다. 지난 예약도 지운다. */
    fun deleteAllByMemberId(memberId: MemberId)

    /** 그 tenant의 예약을 모두 지운다. */
    fun deleteAllByTenantId(tenantId: TenantId)
}
