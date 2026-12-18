package io.github.coolcool.jabatda.reservation.presentation

import io.github.coolcool.jabatda.common.application.TenantScope
import io.github.coolcool.jabatda.common.domain.ReservationId
import io.github.coolcool.jabatda.common.domain.ResourceId
import io.github.coolcool.jabatda.common.presentation.RuleBody
import io.github.coolcool.jabatda.reservation.application.CancelReservationCommand
import io.github.coolcool.jabatda.reservation.application.CountReservationsQuery
import io.github.coolcool.jabatda.reservation.application.ListReservationsQuery
import io.github.coolcool.jabatda.reservation.application.PreviewRuleChangeQuery
import io.github.coolcool.jabatda.reservation.application.ReservationResult
import io.github.coolcool.jabatda.reservation.application.ReservationService
import io.github.coolcool.jabatda.reservation.application.ReserveCommand
import jakarta.validation.Valid
import jakarta.validation.constraints.Size
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.time.Instant

/** [canCancel]은 요청자가 지금 이 예약을 취소할 수 있는가다. */
data class ReservationResponse(
    val id: Long,
    val resourceId: Long,
    val resourceName: String,
    val memberId: Long,
    val memberName: String,
    val start: Instant,
    val end: Instant,
    val memo: String,
    val canCancel: Boolean,
) {
    companion object {
        fun from(result: ReservationResult) = ReservationResponse(
            id = result.id.value,
            resourceId = result.resourceId.value,
            resourceName = result.resourceName,
            memberId = result.memberId.value,
            memberName = result.memberName,
            start = result.start,
            end = result.end,
            memo = result.memo,
            canCancel = result.cancellable,
        )
    }
}

/** [start]와 [end]는 시간대가 붙은 시각(예: `2026-12-17T01:00:00Z`)이다. */
data class ReserveRequest(
    val resourceId: Long,
    val start: Instant,
    val end: Instant,
    @field:Size(max = 100, message = "메모는 100자까지 쓸 수 있습니다.")
    val memo: String,
)

data class RulePreviewRequest(@field:Valid val rule: RuleBody)

data class RulePreviewResponse(val lostReservationCount: Int)

data class ReservationCountResponse(val count: Long)

@RestController
@RequestMapping("/api/tenants/{tenantId}")
class ReservationController(private val reservationService: ReservationService) {
    /** 구간 [from, to)와 겹치는 예약. 시작 시각 순이다. */
    @GetMapping("/reservations")
    fun list(scope: TenantScope, @RequestParam from: Instant, @RequestParam to: Instant): List<ReservationResponse> =
        reservationService.list(ListReservationsQuery(scope.actor, scope.tenantId, from, to))
            .map(ReservationResponse::from)

    @GetMapping("/my-reservations")
    fun listMine(scope: TenantScope): List<ReservationResponse> =
        reservationService.listMine(scope.actor, scope.tenantId).map(ReservationResponse::from)

    @PostMapping("/reservations")
    @ResponseStatus(HttpStatus.CREATED)
    fun reserve(scope: TenantScope, @Valid @RequestBody request: ReserveRequest): ReservationResponse =
        ReservationResponse.from(
            reservationService.reserve(
                ReserveCommand(
                    by = scope.actor,
                    tenantId = scope.tenantId,
                    resourceId = ResourceId(request.resourceId),
                    start = request.start,
                    end = request.end,
                    memo = request.memo,
                ),
            ),
        )

    @DeleteMapping("/reservations/{reservationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun cancel(scope: TenantScope, @PathVariable reservationId: Long) {
        reservationService.cancel(CancelReservationCommand(scope.actor, scope.tenantId, ReservationId(reservationId)))
    }

    /** 자원의 예약 설정을 이렇게 바꾸면 사라질 예약의 수. 아무것도 바꾸지 않는다. */
    @PostMapping("/resources/{resourceId}/rule-preview")
    fun previewRuleChange(
        scope: TenantScope,
        @PathVariable resourceId: Long,
        @Valid @RequestBody request: RulePreviewRequest,
    ): RulePreviewResponse {
        return RulePreviewResponse(
            reservationService.countLostByRuleChange(
                PreviewRuleChangeQuery(scope.actor, scope.tenantId, ResourceId(resourceId), request.rule.toRule()),
            ),
        )
    }

    /** 그 자원에 잡혀 있는 예약의 수. 비활성으로 바꾸거나 삭제하기 전에 보여 준다. */
    @GetMapping("/resources/{resourceId}/reservation-count")
    fun countByResource(scope: TenantScope, @PathVariable resourceId: Long): ReservationCountResponse =
        ReservationCountResponse(
            reservationService.countByResource(CountReservationsQuery(scope.actor, scope.tenantId, ResourceId(resourceId))),
        )
}
