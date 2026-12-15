package io.github.coolcool.jabatda.reservation.domain

import io.github.coolcool.jabatda.common.domain.Actor
import io.github.coolcool.jabatda.common.domain.DomainException
import io.github.coolcool.jabatda.common.domain.PermissionDeniedException
import io.github.coolcool.jabatda.common.domain.ReservationRuleSchedule
import io.github.coolcool.jabatda.common.domain.ResourceId
import io.github.coolcool.jabatda.common.domain.TenantId
import java.time.ZoneId

/** 예약을 받지 않는 자원이다. */
class ResourceNotReservableException : DomainException("예약을 받지 않는 자원이다.")

/** 자원의 예약 설정(예약 단위 시간, 예약 가능 시간)에 맞지 않는 예약 시간이다. */
class ReservationTimeNotAcceptedException : DomainException("이 자원의 예약 단위 시간이나 예약 가능 시간에 맞지 않는 예약 시간이다.")

/** 같은 자원에 시간이 겹치는 예약이 이미 있다. */
class ReservationConflictException : DomainException("그 시간에 이미 예약이 있다.")

/**
 * 예약하려는 자원에 대해 예약 판단에 필요한 값.
 * `Resource` 애그리거트를 객체로 넘기지 않기 위해 필요한 값만 담는다.
 */
data class ReservableResource(
    val id: ResourceId,
    val tenantId: TenantId,
    /** 예약을 받는가. 자원이 `ACTIVE`이면 `true`. */
    val reservable: Boolean,
    /** 자원의 예약 설정. `Resource.schedule`이다. */
    val schedule: ReservationRuleSchedule,
    /** 자원이 속한 tenant의 시간대. */
    val timezone: ZoneId,
) {
    /** [timeSlot]이 예약 설정에 맞는가. 칸마다 그 칸이 시작하는 날의 설정으로 검사한다. */
    fun accepts(timeSlot: TimeSlot): Boolean = schedule.accepts(timeSlot.start, timeSlot.end, timezone)
}

/**
 * 예약을 만든다. 자원의 상태·예약 설정과 같은 자원의 다른 예약을 함께 봐야 하므로 도메인 서비스다.
 *
 * 겹침 검사는 사전 조회만으로는 동시에 들어온 두 요청을 막지 못한다. 락이나 DB 제약으로 따로 보장해야 한다.
 */
class ReservationRegistrar(
    private val reservationRepository: ReservationRepository,
) {
    /**
     * 예약하고 저장한다.
     *
     * - 예약은 그 자원이 속한 tenant의 구성원만 한다. 전체 관리자는 예약할 수 없다.
     * - 자원이 예약을 받는 상태여야 한다.
     * - 예약 시간이 자원의 예약 설정에 맞아야 한다.
     * - 같은 자원에 시간이 겹치는 예약이 없어야 한다. 이미 지난 시간인지는 검사하지 않는다.
     */
    fun reserve(by: Actor, resource: ReservableResource, timeSlot: TimeSlot, memo: String = ""): Reservation {
        if (by !is Actor.TenantMember || by.tenantId != resource.tenantId) {
            throw PermissionDeniedException("이 자원을 예약할 수 없다.")
        }
        if (!resource.reservable) {
            throw ResourceNotReservableException()
        }
        if (!resource.accepts(timeSlot)) {
            throw ReservationTimeNotAcceptedException()
        }
        if (reservationRepository.existsOverlapping(resource.id, timeSlot)) {
            throw ReservationConflictException()
        }
        return reservationRepository.save(Reservation(resource.tenantId, resource.id, by.memberId, timeSlot, memo))
    }
}
