package io.github.coolcool.jabatda.reservation.domain

import io.github.coolcool.jabatda.common.domain.Actor
import io.github.coolcool.jabatda.common.domain.DomainException
import io.github.coolcool.jabatda.common.domain.InvalidValueException
import io.github.coolcool.jabatda.common.domain.MemberId
import io.github.coolcool.jabatda.common.domain.PermissionDeniedException
import io.github.coolcool.jabatda.common.domain.ReservationId
import io.github.coolcool.jabatda.common.domain.ResourceId
import io.github.coolcool.jabatda.common.domain.TenantId
import java.time.Instant

/** 이미 시작한 예약은 일반 사용자가 취소할 수 없다. */
class ReservationAlreadyStartedException : DomainException("이미 시작한 예약은 취소할 수 없다.")

/**
 * 예약. 어떤 구성원이 어떤 자원을 어떤 시간에 쓴다는 약속이다.
 *
 * 상태 값이 없다. 예약은 있거나 없거나 둘 중 하나이며, 취소한 예약은 기록으로 남기지 않고 지운다.
 * 자원이 `ACTIVE`인지, 예약 시간이 자원의 예약 설정에 맞는지, 같은 자원에 시간이 겹치는 예약이 없는지는 다른 애그리거트를 함께 봐야 하므로
 * 도메인 서비스가 판단한다.
 */
class Reservation private constructor(
    id: ReservationId,
    tenantId: TenantId,
    resourceId: ResourceId,
    memberId: MemberId,
    timeSlot: TimeSlot,
    memo: String,
) {
    constructor(
        tenantId: TenantId,
        resourceId: ResourceId,
        memberId: MemberId,
        timeSlot: TimeSlot,
        memo: String = "",
    ) : this(ReservationId(0), tenantId, resourceId, memberId, timeSlot, memo)

    val id: ReservationId = id

    val tenantId: TenantId = tenantId

    val resourceId: ResourceId = resourceId

    /** 누가 예약했는가. 예약은 구성원만 한다. */
    val memberId: MemberId = memberId

    val timeSlot: TimeSlot = timeSlot

    /** 메모. 예약한 사람이 남기는 짧은 글이며, 없으면 빈 문자열이다. */
    val memo: String = normalizeMemo(memo)

    /** 같은 자원의 예약이고 예약 시간이 겹치는가. */
    fun conflictsWith(resourceId: ResourceId, timeSlot: TimeSlot): Boolean =
        this.resourceId == resourceId && this.timeSlot.overlaps(timeSlot)

    /**
     * 취소한다. [by]가 [now]에 이 예약을 취소할 수 있는지 검증하고, 안 되면 예외를 던진다.
     * 통과하면 호출한 쪽이 이 예약을 저장소에서 삭제한다.
     *
     * - 전체 관리자와 이 tenant의 관리자는 시점과 상관없이 취소할 수 있다.
     * - 일반 사용자는 자기 예약을 시작 시각 전까지만 취소할 수 있다.
     */
    fun cancel(by: Actor, now: Instant) {
        if (by.canManage(tenantId)) {
            return
        }
        if (!isOwnedBy(by)) {
            throw PermissionDeniedException("다른 사람의 예약은 취소할 수 없다.")
        }
        if (timeSlot.hasStarted(now)) {
            throw ReservationAlreadyStartedException()
        }
    }

    /** [by]가 [now]에 이 예약을 취소할 수 있는가. [cancel]이 예외 없이 통과하는 조건과 같다. */
    fun canBeCancelledBy(by: Actor, now: Instant): Boolean =
        by.canManage(tenantId) || (isOwnedBy(by) && !timeSlot.hasStarted(now))

    private fun isOwnedBy(by: Actor): Boolean =
        by is Actor.TenantMember && by.tenantId == tenantId && by.memberId == memberId

    override fun equals(other: Any?): Boolean =
        this === other || (other is Reservation && id.value != 0L && id == other.id)

    override fun hashCode(): Int = Reservation::class.hashCode()

    companion object {
        const val MEMO_MAX_LENGTH = 100

        /**
         * 저장되어 있던 값으로 되살린다. 리포지토리 구현만 쓴다.
         * 새로 만드는 것이 아니므로 겹침이나 예약 설정 같은 예약 규칙은 다시 검사하지 않는다.
         */
        fun restore(
            id: ReservationId,
            tenantId: TenantId,
            resourceId: ResourceId,
            memberId: MemberId,
            timeSlot: TimeSlot,
            memo: String,
        ): Reservation = Reservation(id, tenantId, resourceId, memberId, timeSlot, memo)

        private fun normalizeMemo(memo: String): String {
            val trimmed = memo.trim()
            if (trimmed.length > MEMO_MAX_LENGTH) {
                throw InvalidValueException("메모는 ${MEMO_MAX_LENGTH}자를 넘을 수 없다.")
            }
            return trimmed
        }
    }
}
