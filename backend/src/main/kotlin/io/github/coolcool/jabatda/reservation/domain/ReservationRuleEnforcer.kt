package io.github.coolcool.jabatda.reservation.domain

import io.github.coolcool.jabatda.common.domain.Actor
import java.time.LocalDate

/**
 * 자원의 예약 설정이 바뀔 때, 새 설정에 맞지 않게 된 예약을 찾아 지운다.
 * 자원의 예약 설정과 그 자원의 예약들을 함께 봐야 하므로 도메인 서비스다.
 *
 * 대상은 새 설정이 적용되는 날(`from`)부터의 예약이다. 그날 0시(tenant의 시간대)보다 뒤에 끝나는 예약을 모두 검사하므로,
 * 설정이 바뀌는 날을 걸친 예약도 들어간다. 그 전에 끝나는 예약은 건드리지 않는다.
 * 지운 예약은 설정을 되돌려도 돌아오지 않는다.
 *
 * `from`은 설정을 바꾸는 날의 다음 날이다. 자원의 `schedule`에서 읽지 않고 따로 받는 이유는,
 * 바꾸기로 해 둔 설정을 같은 날 되돌리면 `schedule`에 예정된 변경이 남지 않기 때문이다.
 * 그때도 그 사이에 들어온 예약이 되돌린 설정에 맞는지 검사해야 한다.
 */
class ReservationRuleEnforcer(
    private val reservationRepository: ReservationRepository,
) {
    /**
     * [resource]의 예약 설정대로라면 사라질 예약의 수. 설정을 바꾸기 전에 확인용으로 보여 준다.
     * [resource]에는 바꾼 뒤의 예약 설정(`Resource.previewRuleChange`)을 담아 넘긴다.
     */
    fun countUnacceptable(by: Actor, resource: ReservableResource, from: LocalDate): Int {
        by.requireCanManage(resource.tenantId)
        return findUnacceptable(resource, from).size
    }

    /** [resource]의 바뀐 예약 설정에 맞지 않는 예약을 지우고, 지운 수를 돌려준다. */
    fun deleteUnacceptable(by: Actor, resource: ReservableResource, from: LocalDate): Int {
        by.requireCanManage(resource.tenantId)
        val unacceptable = findUnacceptable(resource, from)
        unacceptable.forEach(reservationRepository::delete)
        return unacceptable.size
    }

    private fun findUnacceptable(resource: ReservableResource, from: LocalDate): List<Reservation> =
        reservationRepository
            .findAllByResourceIdEndingAfter(resource.id, from.atStartOfDay(resource.timezone).toInstant())
            .filterNot { resource.accepts(it.timeSlot) }
}
