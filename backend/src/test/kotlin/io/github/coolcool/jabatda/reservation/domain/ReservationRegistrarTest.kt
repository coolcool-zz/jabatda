package io.github.coolcool.jabatda.reservation.domain

import io.github.coolcool.jabatda.common.domain.Actor
import io.github.coolcool.jabatda.common.domain.InvalidValueException
import io.github.coolcool.jabatda.common.domain.MemberId
import io.github.coolcool.jabatda.common.domain.MemberRole
import io.github.coolcool.jabatda.common.domain.PermissionDeniedException
import io.github.coolcool.jabatda.common.domain.ReservationId
import io.github.coolcool.jabatda.common.domain.ReservationRule
import io.github.coolcool.jabatda.common.domain.ReservationRuleSchedule
import io.github.coolcool.jabatda.common.domain.ResourceId
import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.common.domain.UserId
import io.github.coolcool.jabatda.common.domain.withGeneratedId
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class FakeReservationRepository : ReservationRepository {
    val reservations = mutableListOf<Reservation>()
    private var sequence = 0L

    override fun findById(id: ReservationId): Reservation? = reservations.find { it.id == id }
    override fun existsOverlapping(resourceId: ResourceId, timeSlot: TimeSlot): Boolean =
        reservations.any { it.conflictsWith(resourceId, timeSlot) }

    override fun countByResourceId(resourceId: ResourceId): Long =
        reservations.count { it.resourceId == resourceId }.toLong()

    override fun findAllByResourceIdEndingAfter(resourceId: ResourceId, instant: Instant): List<Reservation> =
        reservations.filter { it.resourceId == resourceId && it.timeSlot.end.isAfter(instant) }

    override fun save(reservation: Reservation): Reservation {
        if (reservation.id.value == 0L) {
            reservations += reservation.withGeneratedId(++sequence)
        }
        return reservation
    }

    override fun delete(reservation: Reservation) {
        reservations.removeIf { it.id == reservation.id }
    }

    override fun deleteAllByResourceId(resourceId: ResourceId) {
        reservations.removeIf { it.resourceId == resourceId }
    }

    override fun deleteAllByMemberId(memberId: MemberId) {
        reservations.removeIf { it.memberId == memberId }
    }

    override fun deleteAllByTenantId(tenantId: TenantId) {
        reservations.removeIf { it.tenantId == tenantId }
    }
}

class ReservationRegistrarTest {

    private val acme = TenantId("acme")
    private val utc = ZoneId.of("UTC")
    private val roomA = ReservableResource(ResourceId(1), acme, reservable = true, ReservationRuleSchedule(), utc)
    private val roomB = ReservableResource(ResourceId(2), acme, reservable = true, ReservationRuleSchedule(), utc)
    private val member = Actor.TenantMember(UserId(1), acme, MemberId(10), MemberRole.MEMBER)
    private val admin = Actor.TenantMember(UserId(2), acme, MemberId(20), MemberRole.ADMIN)

    private val repository = FakeReservationRepository()
    private val registrar = ReservationRegistrar(repository)

    private fun slot(startHour: Int, endHour: Int) = TimeSlot(
        Instant.parse("2026-12-12T%02d:00:00Z".format(startHour)),
        Instant.parse("2026-12-12T%02d:00:00Z".format(endHour)),
    )

    @Test
    fun `구성원이 예약하면 그 구성원의 예약으로 저장된다`() {
        val reservation = registrar.reserve(member, roomA, slot(10, 11))

        assertEquals(acme, reservation.tenantId)
        assertEquals(roomA.id, reservation.resourceId)
        assertEquals(member.memberId, reservation.memberId)
        assertEquals(reservation, repository.findById(reservation.id))
    }

    @Test
    fun `tenant 관리자도 예약할 수 있다`() {
        registrar.reserve(admin, roomA, slot(10, 11))

        assertEquals(1, repository.countByResourceId(roomA.id))
    }

    @Test
    fun `전체 관리자와 다른 tenant의 구성원은 예약할 수 없다`() {
        val outsider = Actor.TenantMember(UserId(3), TenantId("other"), MemberId(30), MemberRole.ADMIN)

        assertFailsWith<PermissionDeniedException> { registrar.reserve(Actor.SystemAdmin(UserId(9), acme), roomA, slot(10, 11)) }
        assertFailsWith<PermissionDeniedException> { registrar.reserve(outsider, roomA, slot(10, 11)) }
        assertTrue(repository.reservations.isEmpty())
    }

    @Test
    fun `비활성 자원은 예약할 수 없다`() {
        assertFailsWith<ResourceNotReservableException> {
            registrar.reserve(member, roomA.copy(reservable = false), slot(10, 11))
        }
    }

    @Test
    fun `자원의 예약 설정에 맞지 않는 예약 시간은 예약할 수 없다`() {
        val hourly = roomA.copy(
            schedule = ReservationRuleSchedule(ReservationRule(60, LocalTime.of(9, 0), LocalTime.of(18, 0))),
        )
        val halfPast = TimeSlot(Instant.parse("2026-12-12T10:30:00Z"), Instant.parse("2026-12-12T11:30:00Z"))

        assertFailsWith<ReservationTimeNotAcceptedException> { registrar.reserve(member, hourly, halfPast) }
        assertFailsWith<ReservationTimeNotAcceptedException> { registrar.reserve(member, hourly, slot(17, 19)) }
        registrar.reserve(member, hourly, slot(9, 18))

        assertEquals(1, repository.reservations.size)
    }

    @Test
    fun `예약 설정은 tenant의 시간대로 본다`() {
        val seoulMorning = roomA.copy(
            schedule = ReservationRuleSchedule(ReservationRule(60, LocalTime.of(9, 0), LocalTime.of(12, 0))),
            timezone = ZoneId.of("Asia/Seoul"),
        )

        // UTC 0시~1시는 한국 시간 9시~10시다.
        registrar.reserve(member, seoulMorning, slot(0, 1))
        assertFailsWith<ReservationTimeNotAcceptedException> { registrar.reserve(member, seoulMorning, slot(9, 10)) }
    }

    @Test
    fun `메모를 남길 수 있고 100자를 넘으면 예약할 수 없다`() {
        val reservation = registrar.reserve(member, roomA, slot(10, 11), "  주간 회의  ")

        assertEquals("주간 회의", reservation.memo)
        assertEquals("", registrar.reserve(member, roomA, slot(11, 12)).memo)
        assertFailsWith<InvalidValueException> {
            registrar.reserve(member, roomA, slot(12, 13), "가".repeat(Reservation.MEMO_MAX_LENGTH + 1))
        }
        assertEquals(2, repository.reservations.size)
    }

    @Test
    fun `같은 자원에 시간이 겹치는 예약이 있으면 예약할 수 없다`() {
        registrar.reserve(member, roomA, slot(10, 12))

        assertFailsWith<ReservationConflictException> { registrar.reserve(admin, roomA, slot(11, 13)) }
        assertFailsWith<ReservationConflictException> { registrar.reserve(member, roomA, slot(10, 12)) }
        assertEquals(1, repository.reservations.size)
    }

    @Test
    fun `맞닿은 예약 시간과 다른 자원의 같은 예약 시간은 예약할 수 있다`() {
        registrar.reserve(member, roomA, slot(10, 11))

        registrar.reserve(admin, roomA, slot(11, 12))
        registrar.reserve(admin, roomA, slot(9, 10))
        registrar.reserve(admin, roomB, slot(10, 11))

        assertEquals(4, repository.reservations.size)
    }

    @Test
    fun `이미 지난 시간도 예약할 수 있다`() {
        val past = TimeSlot(Instant.parse("2020-01-01T10:00:00Z"), Instant.parse("2020-01-01T11:00:00Z"))

        registrar.reserve(member, roomA, past)

        assertEquals(1, repository.reservations.size)
    }
}
