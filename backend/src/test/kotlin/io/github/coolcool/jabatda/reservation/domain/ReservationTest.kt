package io.github.coolcool.jabatda.reservation.domain

import io.github.coolcool.jabatda.common.domain.Actor
import io.github.coolcool.jabatda.common.domain.MemberId
import io.github.coolcool.jabatda.common.domain.MemberRole
import io.github.coolcool.jabatda.common.domain.PermissionDeniedException
import io.github.coolcool.jabatda.common.domain.ResourceId
import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.common.domain.UserId
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ReservationTest {

    private val tenantId = TenantId("acme")
    private val start = Instant.parse("2026-12-12T10:00:00Z")
    private val end = Instant.parse("2026-12-12T11:00:00Z")
    private val beforeStart = start.minusSeconds(1)
    private val afterEnd = end.plusSeconds(3600)

    private val reservation = Reservation(tenantId, ResourceId(1), MemberId(10), TimeSlot(start, end))

    private fun member(memberId: Long, role: MemberRole = MemberRole.MEMBER, tenant: TenantId = tenantId) =
        Actor.TenantMember(UserId(memberId + 100), tenant, MemberId(memberId), role)

    @Test
    fun `일반 사용자는 자기 예약을 시작 시각 전까지 취소할 수 있다`() {
        reservation.cancel(member(10), beforeStart)
    }

    @Test
    fun `일반 사용자는 시작 시각부터는 자기 예약을 취소할 수 없다`() {
        assertFailsWith<ReservationAlreadyStartedException> { reservation.cancel(member(10), start) }
        assertFailsWith<ReservationAlreadyStartedException> { reservation.cancel(member(10), afterEnd) }
    }

    @Test
    fun `일반 사용자는 다른 사람의 예약을 취소할 수 없다`() {
        assertFailsWith<PermissionDeniedException> { reservation.cancel(member(11), beforeStart) }
    }

    @Test
    fun `tenant 관리자는 자기 tenant의 예약을 시점과 상관없이 취소할 수 있다`() {
        reservation.cancel(member(11, MemberRole.ADMIN), afterEnd)
    }

    @Test
    fun `다른 tenant의 관리자와 구성원은 취소할 수 없다`() {
        val other = TenantId("other")

        assertFailsWith<PermissionDeniedException> { reservation.cancel(member(11, MemberRole.ADMIN, other), beforeStart) }
        assertFailsWith<PermissionDeniedException> { reservation.cancel(member(10, MemberRole.MEMBER, other), beforeStart) }
    }

    @Test
    fun `전체 관리자는 시점과 상관없이 취소할 수 있다`() {
        reservation.cancel(Actor.SystemAdmin(UserId(1)), afterEnd)
    }

    @Test
    fun `같은 자원이고 예약 시간이 겹칠 때만 충돌한다`() {
        val overlapping = TimeSlot(start.plusSeconds(1800), end.plusSeconds(1800))
        val adjacent = TimeSlot(end, end.plusSeconds(3600))

        assertTrue(reservation.conflictsWith(ResourceId(1), overlapping))
        assertFalse(reservation.conflictsWith(ResourceId(2), overlapping))
        assertFalse(reservation.conflictsWith(ResourceId(1), adjacent))
    }
}
