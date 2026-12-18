package io.github.coolcool.jabatda.reservation.infrastructure

import io.github.coolcool.jabatda.common.domain.MemberId
import io.github.coolcool.jabatda.common.domain.ReservationId
import io.github.coolcool.jabatda.common.domain.ResourceId
import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.reservation.domain.Reservation
import io.github.coolcool.jabatda.reservation.domain.TimeSlot
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ReservationMapperTest {
    private val timeSlot = TimeSlot(Instant.parse("2026-12-20T01:00:00Z"), Instant.parse("2026-12-20T02:30:00Z"))

    @Test
    fun `도메인 객체를 엔티티로 바꿨다가 되돌리면 모든 값이 그대로다`() {
        val reservation = Reservation.restore(
            ReservationId(8), TenantId("acme"), ResourceId(4), MemberId(3), timeSlot, "주간 회의",
        )

        val entity = ReservationMapper.toEntity(reservation)
        val restored = ReservationMapper.toDomain(entity)

        assertEquals(timeSlot.start, entity.startAt)
        assertEquals(timeSlot.end, entity.endAt)
        assertEquals(ReservationId(8), restored.id)
        assertEquals(TenantId("acme"), restored.tenantId)
        assertEquals(ResourceId(4), restored.resourceId)
        assertEquals(MemberId(3), restored.memberId)
        assertEquals(timeSlot, restored.timeSlot)
        assertEquals("주간 회의", restored.memo)
    }

    @Test
    fun `아직 저장하지 않은 예약의 엔티티에는 ID가 없다`() {
        assertNull(ReservationMapper.toEntity(Reservation(TenantId("acme"), ResourceId(4), MemberId(3), timeSlot)).id)
    }
}
