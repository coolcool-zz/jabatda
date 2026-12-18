package io.github.coolcool.jabatda.reservation.application

import io.github.coolcool.jabatda.common.application.NotFoundException
import io.github.coolcool.jabatda.common.domain.Actor
import io.github.coolcool.jabatda.common.domain.MemberId
import io.github.coolcool.jabatda.common.domain.MemberRemoved
import io.github.coolcool.jabatda.common.domain.PermissionDeniedException
import io.github.coolcool.jabatda.common.domain.ReservationId
import io.github.coolcool.jabatda.common.domain.ReservationRule
import io.github.coolcool.jabatda.common.domain.ResourceClosed
import io.github.coolcool.jabatda.common.domain.ResourceId
import io.github.coolcool.jabatda.common.domain.ResourceRuleChanged
import io.github.coolcool.jabatda.common.domain.TenantDeleted
import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.reservation.domain.ReservableResource
import io.github.coolcool.jabatda.reservation.domain.Reservation
import io.github.coolcool.jabatda.reservation.domain.ReservationRegistrar
import io.github.coolcool.jabatda.reservation.domain.ReservationRepository
import io.github.coolcool.jabatda.reservation.domain.ReservationRuleEnforcer
import io.github.coolcool.jabatda.reservation.domain.TimeSlot
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Instant
import java.time.LocalDate

/** 예약하려는 자원을 읽는 창구. 구현은 infrastructure 계층에서 `resource` 컨텍스트에 연결한다. */
interface ResourceCatalog {
    /** 없으면 `null`. 상태와 상관없이 돌려준다. */
    fun find(resourceId: ResourceId): ReservableResource?

    /**
     * [find]와 같지만 그 자원을 트랜잭션이 끝날 때까지 잠근다.
     * 같은 자원에 대한 예약이 동시에 들어와도 겹침 검사와 저장이 한 번에 하나씩 진행되게 한다.
     */
    fun findForUpdate(resourceId: ResourceId): ReservableResource?

    /** 그 자원의 예약 설정을 [newRule]로 바꾼다면 어떻게 되는지. 자원을 바꾸지는 않는다. 없으면 `null`. */
    fun previewRuleChange(resourceId: ResourceId, newRule: ReservationRule): RuleChangePreview?
}

/** [resource]는 바꾼 뒤의 예약 설정을 담고 있고, [from]은 그 설정이 적용되기 시작하는 날이다. */
data class RuleChangePreview(val resource: ReservableResource, val from: LocalDate)

/** 예약 한 건에 화면이 함께 보여 주는 이름을 붙인 것. */
data class ReservationView(val reservation: Reservation, val resourceName: String, val memberName: String)

/** 예약 목록 조회. 예약에 자원 이름과 예약한 사람 이름을 붙여 읽는다. 구현은 infrastructure 계층에 둔다. */
interface ReservationQueries {
    /**
     * 그 tenant의 예약 가운데 구간 [from, to)와 겹치는 것. 겹침의 기준은 `TimeSlot.overlaps`와 같아서,
     * [from]에 딱 끝나거나 [to]에 딱 시작하는 예약은 들어가지 않는다.
     * 예약을 받는 자원(`ACTIVE`)의 예약만 돌려준다. 시작 시각 순이다.
     */
    fun findAllOverlapping(tenantId: TenantId, from: Instant, to: Instant): List<ReservationView>

    /** 그 구성원이 한 예약 전부. 지난 예약도 들어간다. 시작 시각 순이다. */
    fun findAllByMemberId(memberId: MemberId): List<ReservationView>

    /** 없으면 `null`. */
    fun findById(id: ReservationId): ReservationView?
}

data class ReservationResult(
    val id: ReservationId,
    val resourceId: ResourceId,
    val resourceName: String,
    val memberId: MemberId,
    val memberName: String,
    val start: Instant,
    val end: Instant,
    val memo: String,
    /** 요청자가 지금 이 예약을 취소할 수 있는가. */
    val cancellable: Boolean,
)

data class ListReservationsQuery(val by: Actor, val tenantId: TenantId, val from: Instant, val to: Instant)

data class ReserveCommand(
    val by: Actor,
    val tenantId: TenantId,
    val resourceId: ResourceId,
    val start: Instant,
    val end: Instant,
    val memo: String,
)

data class CancelReservationCommand(val by: Actor, val tenantId: TenantId, val reservationId: ReservationId)

data class PreviewRuleChangeQuery(
    val by: Actor,
    val tenantId: TenantId,
    val resourceId: ResourceId,
    val rule: ReservationRule,
)

data class CountReservationsQuery(val by: Actor, val tenantId: TenantId, val resourceId: ResourceId)

@Service
class ReservationService(
    private val reservationRepository: ReservationRepository,
    private val reservationQueries: ReservationQueries,
    private val reservationRegistrar: ReservationRegistrar,
    private val reservationRuleEnforcer: ReservationRuleEnforcer,
    private val resourceCatalog: ResourceCatalog,
    private val clock: Clock,
) {
    @Transactional(readOnly = true)
    fun list(query: ListReservationsQuery): List<ReservationResult> {
        val now = clock.instant()
        return reservationQueries.findAllOverlapping(query.tenantId, query.from, query.to)
            .map { it.toResult(query.by, now) }
    }

    /** 요청자가 한 예약 전부. 예약은 구성원만 하므로 전체 관리자에게는 내 예약이 없다. */
    @Transactional(readOnly = true)
    fun listMine(by: Actor, tenantId: TenantId): List<ReservationResult> {
        val member = (by as? Actor.TenantMember)?.takeIf { it.tenantId == tenantId }
            ?: throw PermissionDeniedException("구성원만 자기 예약을 볼 수 있다.")
        val now = clock.instant()
        return reservationQueries.findAllByMemberId(member.memberId).map { it.toResult(by, now) }
    }

    /** 예약한다. 자원을 잠그고 읽으므로 같은 자원에 겹치는 예약이 동시에 들어와도 하나만 성공한다. */
    @Transactional
    fun reserve(command: ReserveCommand): ReservationResult {
        val resource = resourceCatalog.findForUpdate(command.resourceId)?.takeIf { it.tenantId == command.tenantId }
            ?: throw NotFoundException()
        val reservation = reservationRegistrar.reserve(
            command.by, resource, TimeSlot(command.start, command.end), command.memo,
        )
        val view = reservationQueries.findById(reservation.id) ?: throw NotFoundException()
        return view.toResult(command.by, clock.instant())
    }

    @Transactional
    fun cancel(command: CancelReservationCommand) {
        val reservation = reservationRepository.findById(command.reservationId)
            ?.takeIf { it.tenantId == command.tenantId }
            ?: throw NotFoundException()
        reservation.cancel(command.by, clock.instant())
        reservationRepository.delete(reservation)
    }

    /** 예약 설정을 이렇게 바꾸면 사라질 예약의 수. 아무것도 바꾸지 않는다. */
    @Transactional(readOnly = true)
    fun countLostByRuleChange(query: PreviewRuleChangeQuery): Int {
        val preview = resourceCatalog.previewRuleChange(query.resourceId, query.rule)
            ?.takeIf { it.resource.tenantId == query.tenantId }
            ?: throw NotFoundException()
        return reservationRuleEnforcer.countUnacceptable(query.by, preview.resource, preview.from)
    }

    /** 그 자원에 잡혀 있는 예약의 수. 자원을 비활성으로 바꾸거나 삭제하면 모두 사라진다. */
    @Transactional(readOnly = true)
    fun countByResource(query: CountReservationsQuery): Long {
        query.by.requireCanManage(query.tenantId)
        val resource = resourceCatalog.find(query.resourceId)?.takeIf { it.tenantId == query.tenantId }
            ?: throw NotFoundException()
        return reservationRepository.countByResourceId(resource.id)
    }

    private fun ReservationView.toResult(by: Actor, now: Instant) = ReservationResult(
        id = reservation.id,
        resourceId = reservation.resourceId,
        resourceName = resourceName,
        memberId = reservation.memberId,
        memberName = memberName,
        start = reservation.timeSlot.start,
        end = reservation.timeSlot.end,
        memo = reservation.memo,
        cancellable = reservation.canBeCancelledBy(by, now),
    )
}

/** 다른 컨텍스트에서 일어난 일에 맞춰 예약을 정리한다. 알린 쪽의 트랜잭션 안에서 돈다. */
@Component
class ReservationEventListener(
    private val reservationRepository: ReservationRepository,
    private val reservationRuleEnforcer: ReservationRuleEnforcer,
) {
    @EventListener
    fun on(event: ResourceClosed) {
        reservationRepository.deleteAllByResourceId(event.resourceId)
    }

    /** 바뀐 예약 설정에 맞지 않게 된 예약을 지운다. */
    @EventListener
    fun on(event: ResourceRuleChanged) {
        val resource = ReservableResource(
            id = event.resourceId,
            tenantId = event.tenantId,
            reservable = true,
            schedule = event.schedule,
            timezone = event.timezone,
        )
        reservationRuleEnforcer.deleteUnacceptable(event.by, resource, event.from)
    }

    @EventListener
    fun on(event: MemberRemoved) {
        reservationRepository.deleteAllByMemberId(event.memberId)
    }

    @EventListener
    fun on(event: TenantDeleted) {
        reservationRepository.deleteAllByTenantId(event.tenantId)
    }
}
