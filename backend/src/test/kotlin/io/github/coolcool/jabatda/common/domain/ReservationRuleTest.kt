package io.github.coolcool.jabatda.common.domain

import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ReservationRuleTest {

    private val seoul = ZoneId.of("Asia/Seoul")

    private fun time(text: String): LocalTime = LocalTime.parse(text)
    private fun at(text: String): Instant = LocalDateTime.parse(text).atZone(seoul).toInstant()
    private fun ReservationRule.accepts(start: String, end: String): Boolean =
        ReservationRuleSchedule(this).accepts(at(start), at(end), seoul)

    @Test
    fun `기본값은 30분 단위에 하루 종일이다`() {
        val rule = ReservationRule()

        assertEquals(30, rule.unitMinutes)
        assertEquals(1440, rule.windowMinutes)
        assertTrue(rule.isAllDay)
    }

    @Test
    fun `예약 단위 시간은 10분의 배수이고 10분에서 하루 사이다`() {
        ReservationRule(10)
        ReservationRule(1440)

        assertFailsWith<InvalidValueException> { ReservationRule(0) }
        assertFailsWith<InvalidValueException> { ReservationRule(15) }
        assertFailsWith<InvalidValueException> { ReservationRule(1450) }
    }

    @Test
    fun `예약 가능 시간은 10분 단위로 정한다`() {
        assertFailsWith<InvalidValueException> { ReservationRule(10, time("09:05"), time("18:00")) }
        assertFailsWith<InvalidValueException> { ReservationRule(10, time("09:00"), time("18:00:30")) }
    }

    @Test
    fun `예약 가능 시간의 길이는 예약 단위 시간으로 나누어떨어져야 한다`() {
        ReservationRule(50, time("09:00"), time("17:20"))

        assertFailsWith<InvalidValueException> { ReservationRule(50, time("09:00"), time("18:00")) }
        assertFailsWith<InvalidValueException> { ReservationRule(50) }
    }

    @Test
    fun `끝이 시작보다 이르면 다음 날까지다`() {
        val overnight = ReservationRule(60, time("22:00"), time("06:00"))

        assertEquals(480, overnight.windowMinutes)
        assertFalse(overnight.isAllDay)
    }

    @Test
    fun `칸은 예약 가능 시간의 시작부터 센다`() {
        val rule = ReservationRule(50, time("09:00"), time("17:20"))

        assertTrue(rule.accepts("2026-12-14T09:00", "2026-12-14T09:50"))
        assertTrue(rule.accepts("2026-12-14T09:50", "2026-12-14T11:30"))
        assertTrue(rule.accepts("2026-12-14T16:30", "2026-12-14T17:20"))
        assertFalse(rule.accepts("2026-12-14T10:00", "2026-12-14T10:50"))
        assertFalse(rule.accepts("2026-12-14T09:00", "2026-12-14T10:00"))
    }

    @Test
    fun `예약 가능 시간 밖은 받지 않는다`() {
        val rule = ReservationRule(60, time("09:00"), time("18:00"))

        assertFalse(rule.accepts("2026-12-14T08:00", "2026-12-14T09:00"))
        assertFalse(rule.accepts("2026-12-14T17:00", "2026-12-14T19:00"))
        assertFalse(rule.accepts("2026-12-14T18:00", "2026-12-14T19:00"))
        assertTrue(rule.accepts("2026-12-14T09:00", "2026-12-14T18:00"))
    }

    @Test
    fun `초 단위가 붙은 시각은 받지 않는다`() {
        val rule = ReservationRule()

        assertFalse(rule.accepts("2026-12-14T09:00:01", "2026-12-14T09:30:01"))
        assertFalse(rule.accepts("2026-12-14T09:00", "2026-12-14T09:30:01"))
    }

    @Test
    fun `하루 종일인 자원은 날을 넘겨 이어지는 예약을 받는다`() {
        assertTrue(ReservationRule(60).accepts("2026-12-14T22:00", "2026-12-16T03:00"))
        assertTrue(ReservationRule(1440).accepts("2026-12-14T00:00", "2026-12-17T00:00"))
        assertFalse(ReservationRule(1440).accepts("2026-12-14T12:00", "2026-12-15T12:00"))
    }

    @Test
    fun `하루 종일이 아닌 자원은 다음 날 예약 가능 시간으로 이어지는 예약을 받지 않는다`() {
        val rule = ReservationRule(60, time("09:00"), time("18:00"))

        assertFalse(rule.accepts("2026-12-14T17:00", "2026-12-15T10:00"))
    }

    @Test
    fun `자정을 넘기는 예약 가능 시간에서는 자정을 걸친 예약을 받는다`() {
        val overnight = ReservationRule(60, time("22:00"), time("06:00"))

        assertTrue(overnight.accepts("2026-12-14T23:00", "2026-12-15T02:00"))
        assertTrue(overnight.accepts("2026-12-15T05:00", "2026-12-15T06:00"))
        assertFalse(overnight.accepts("2026-12-15T05:00", "2026-12-15T07:00"))
        assertFalse(overnight.accepts("2026-12-15T12:00", "2026-12-15T13:00"))
    }

    @Test
    fun `시간대에 따라 같은 순간이 다르게 판정된다`() {
        val schedule = ReservationRuleSchedule(ReservationRule(60, time("09:00"), time("18:00")))
        val start = at("2026-12-14T09:00")
        val end = at("2026-12-14T10:00")

        assertTrue(schedule.accepts(start, end, seoul))
        assertFalse(schedule.accepts(start, end, ZoneId.of("America/New_York")))
    }
}
