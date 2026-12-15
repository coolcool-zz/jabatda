package io.github.coolcool.jabatda.reservation.domain

import io.github.coolcool.jabatda.common.domain.Actor
import io.github.coolcool.jabatda.common.domain.MemberId
import io.github.coolcool.jabatda.common.domain.MemberRole
import io.github.coolcool.jabatda.common.domain.PermissionDeniedException
import io.github.coolcool.jabatda.common.domain.ReservationRule
import io.github.coolcool.jabatda.common.domain.ReservationRuleSchedule
import io.github.coolcool.jabatda.common.domain.ResourceId
import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.common.domain.UserId
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ReservationRuleEnforcerTest {

    private val acme = TenantId("acme")
    private val seoul = ZoneId.of("Asia/Seoul")
    private val today = LocalDate.of(2026, 12, 14)
    private val tomorrow = today.plusDays(1)
    private val admin = Actor.TenantMember(UserId(1), acme, MemberId(1), MemberRole.ADMIN)
    private val member = Actor.TenantMember(UserId(2), acme, MemberId(2), MemberRole.MEMBER)

    private val repository = FakeReservationRepository()
    private val registrar = ReservationRegistrar(repository)
    private val enforcer = ReservationRuleEnforcer(repository)

    private val before = ReservableResource(ResourceId(1), acme, reservable = true, ReservationRuleSchedule(), seoul)

    /** 30분 단위·하루 종일이던 자원을 오늘 1시간 단위로 바꾼 뒤의 모습. 내일부터 1시간 단위다. */
    private val after = before.copy(schedule = before.schedule.changedTo(ReservationRule(60), today))

    private fun reserve(start: String, end: String): Reservation = registrar.reserve(
        member,
        before,
        TimeSlot(
            LocalDateTime.parse(start).atZone(seoul).toInstant(),
            LocalDateTime.parse(end).atZone(seoul).toInstant(),
        ),
    )

    @Test
    fun `새 설정이 적용되는 날부터의 예약 가운데 맞지 않는 것만 지운다`() {
        val todayHalf = reserve("2026-12-14T10:30", "2026-12-14T11:00")
        val tomorrowHour = reserve("2026-12-15T10:00", "2026-12-15T12:00")
        val tomorrowHalf = reserve("2026-12-15T13:30", "2026-12-15T14:30")
        val nextWeekHalf = reserve("2026-12-21T09:00", "2026-12-21T09:30")

        assertEquals(2, enforcer.countUnacceptable(admin, after, tomorrow))
        assertEquals(4, repository.reservations.size)

        assertEquals(2, enforcer.deleteUnacceptable(admin, after, tomorrow))
        assertEquals(listOf(todayHalf, tomorrowHour), repository.reservations)
        assertEquals(null, repository.findById(tomorrowHalf.id))
        assertEquals(null, repository.findById(nextWeekHalf.id))
    }

    @Test
    fun `설정이 바뀌는 날을 걸친 예약도 검사한다`() {
        val fits = reserve("2026-12-14T23:30", "2026-12-15T01:00")
        reserve("2026-12-15T01:00", "2026-12-15T01:30")

        assertEquals(1, enforcer.deleteUnacceptable(admin, after, tomorrow))
        assertEquals(listOf(fits), repository.reservations)
    }

    @Test
    fun `새 설정이 적용되는 날 0시에 끝나는 예약은 건드리지 않는다`() {
        reserve("2026-12-14T22:30", "2026-12-15T00:00")

        assertEquals(0, enforcer.deleteUnacceptable(admin, after, tomorrow))
        assertEquals(1, repository.reservations.size)
    }

    @Test
    fun `다른 자원의 예약은 건드리지 않는다`() {
        registrar.reserve(
            member,
            before.copy(id = ResourceId(2)),
            TimeSlot(
                LocalDateTime.parse("2026-12-15T13:30").atZone(seoul).toInstant(),
                LocalDateTime.parse("2026-12-15T14:00").atZone(seoul).toInstant(),
            ),
        )

        assertEquals(0, enforcer.deleteUnacceptable(admin, after, tomorrow))
        assertEquals(1, repository.reservations.size)
    }

    @Test
    fun `바꾸기로 해 둔 설정이 없으면 아무것도 지우지 않는다`() {
        reserve("2026-12-15T13:30", "2026-12-15T14:00")

        assertEquals(0, enforcer.countUnacceptable(admin, before, tomorrow))
        assertEquals(0, enforcer.deleteUnacceptable(admin, before, tomorrow))
        assertEquals(1, repository.reservations.size)
    }

    @Test
    fun `바꾸기로 해 둔 설정을 같은 날 되돌려도 그 사이에 들어온 예약을 검사한다`() {
        // 내일부터 9시~18시에 90분 단위로 바꿔 둔 상태에서, 내일 9시~10시 30분 예약이 들어왔다.
        val pending = before.copy(
            schedule = before.schedule.changedTo(ReservationRule(90, LocalTime.of(9, 0), LocalTime.of(18, 0)), today),
        )
        registrar.reserve(
            member,
            pending,
            TimeSlot(
                LocalDateTime.parse("2026-12-15T09:00").atZone(seoul).toInstant(),
                LocalDateTime.parse("2026-12-15T10:30").atZone(seoul).toInstant(),
            ),
        )
        // 같은 날 1시간 단위·하루 종일로 다시 바꾸면 그 예약은 맞지 않는다. 30분 단위로 되돌리면 맞는다.
        val toHourly = pending.copy(schedule = pending.schedule.changedTo(ReservationRule(60), today))
        val reverted = pending.copy(schedule = pending.schedule.changedTo(ReservationRule(), today))

        assertEquals(null, reverted.schedule.next)
        assertEquals(0, enforcer.countUnacceptable(admin, reverted, tomorrow))
        assertEquals(1, enforcer.countUnacceptable(admin, toHourly, tomorrow))
    }

    @Test
    fun `되돌린 설정에 맞지 않는 예약은 예정된 변경이 남지 않아도 지운다`() {
        // 9시~18시에 1시간 단위인 자원을, 내일부터 30분 단위·하루 종일로 바꿔 둔 상태.
        val office = before.copy(
            schedule = ReservationRuleSchedule(ReservationRule(60, LocalTime.of(9, 0), LocalTime.of(18, 0))),
        )
        val pending = office.copy(schedule = office.schedule.changedTo(ReservationRule(), today))
        // 그 사이에 내일 저녁 8시~8시 30분 예약이 들어왔다.
        registrar.reserve(
            member,
            pending,
            TimeSlot(
                LocalDateTime.parse("2026-12-15T20:00").atZone(seoul).toInstant(),
                LocalDateTime.parse("2026-12-15T20:30").atZone(seoul).toInstant(),
            ),
        )

        // 같은 날 원래 설정으로 되돌리면 예정된 변경은 남지 않지만, 그 예약은 원래 설정에 맞지 않는다.
        val reverted = pending.copy(schedule = pending.schedule.changedTo(office.schedule.current, today))

        assertEquals(null, reverted.schedule.next)
        assertEquals(1, enforcer.countUnacceptable(admin, reverted, tomorrow))
        assertEquals(1, enforcer.deleteUnacceptable(admin, reverted, tomorrow))
        assertEquals(0, repository.reservations.size)
    }

    @Test
    fun `tenant를 관리할 수 없으면 세거나 지울 수 없다`() {
        reserve("2026-12-15T13:30", "2026-12-15T14:00")

        assertFailsWith<PermissionDeniedException> { enforcer.countUnacceptable(member, after, tomorrow) }
        assertFailsWith<PermissionDeniedException> { enforcer.deleteUnacceptable(member, after, tomorrow) }
        assertEquals(1, repository.reservations.size)
    }
}
