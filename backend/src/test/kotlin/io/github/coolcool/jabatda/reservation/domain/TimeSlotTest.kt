package io.github.coolcool.jabatda.reservation.domain

import io.github.coolcool.jabatda.common.domain.InvalidValueException
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TimeSlotTest {

    private fun at(hour: Int, minute: Int = 0): Instant =
        Instant.parse("2026-12-12T%02d:%02d:00Z".format(hour, minute))

    private fun slot(startHour: Int, endHour: Int) = TimeSlot(at(startHour), at(endHour))

    @Test
    fun `시작이 끝보다 앞서야 한다`() {
        assertFailsWith<InvalidValueException> { slot(11, 10) }
        assertFailsWith<InvalidValueException> { slot(10, 10) }
    }

    @Test
    fun `맞닿은 예약 시간은 겹치지 않는다`() {
        assertFalse(slot(10, 11).overlaps(slot(11, 12)))
        assertFalse(slot(11, 12).overlaps(slot(10, 11)))
    }

    @Test
    fun `일부가 겹치거나 한쪽이 다른 쪽을 포함하거나 같으면 겹친다`() {
        assertTrue(slot(10, 12).overlaps(slot(11, 13)))
        assertTrue(slot(11, 13).overlaps(slot(10, 12)))
        assertTrue(slot(10, 14).overlaps(slot(11, 12)))
        assertTrue(slot(11, 12).overlaps(slot(10, 14)))
        assertTrue(slot(10, 11).overlaps(slot(10, 11)))
        assertTrue(TimeSlot(at(10), at(11)).overlaps(TimeSlot(at(10, 59), at(12))))
    }

    @Test
    fun `떨어져 있으면 겹치지 않는다`() {
        assertFalse(slot(9, 10).overlaps(slot(11, 12)))
    }

    @Test
    fun `시작 시각이 되는 순간부터 시작한 것이다`() {
        val slot = slot(10, 11)

        assertFalse(slot.hasStarted(at(10).minusNanos(1)))
        assertTrue(slot.hasStarted(at(10)))
        assertTrue(slot.hasStarted(at(12)))
    }
}
