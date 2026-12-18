package io.github.coolcool.jabatda.resource.infrastructure

import io.github.coolcool.jabatda.common.domain.ReservationRule
import io.github.coolcool.jabatda.common.domain.ReservationRuleSchedule
import io.github.coolcool.jabatda.common.domain.ResourceId
import io.github.coolcool.jabatda.common.domain.ScheduledReservationRule
import io.github.coolcool.jabatda.common.domain.TagId
import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.resource.domain.Resource
import io.github.coolcool.jabatda.resource.domain.ResourceStatus
import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class ResourceMapperTest {
    private val current = ReservationRule(60, LocalTime.of(9, 0), LocalTime.of(18, 0))
    private val next = ScheduledReservationRule(
        ReservationRule(30, LocalTime.of(8, 30), LocalTime.of(20, 0)),
        LocalDate.of(2026, 12, 20),
    )

    private fun resource(schedule: ReservationRuleSchedule) = Resource.restore(
        id = ResourceId(4),
        tenantId = TenantId("acme"),
        name = "회의실 A",
        description = "창가 쪽",
        status = ResourceStatus.INACTIVE,
        displayOrder = 3,
        schedule = schedule,
        tagIds = setOf(TagId(21), TagId(22)),
    )

    @Test
    fun `도메인 객체를 엔티티로 바꿨다가 되돌리면 바꾸기로 해 둔 예약 설정까지 모든 값이 그대로다`() {
        val resource = resource(ReservationRuleSchedule(current, next))

        val entity = ResourceMapper.toEntity(resource)
        val restored = ResourceMapper.toDomain(entity)

        assertEquals(4, entity.id)
        assertEquals(ResourceId(4), restored.id)
        assertEquals(TenantId("acme"), restored.tenantId)
        assertEquals("회의실 A", restored.name)
        assertEquals("창가 쪽", restored.description)
        assertEquals(ResourceStatus.INACTIVE, restored.status)
        assertEquals(3, restored.displayOrder)
        assertEquals(ReservationRuleSchedule(current, next), restored.schedule)
        assertEquals(setOf(TagId(21), TagId(22)), restored.tagIds)
    }

    @Test
    fun `바꾸기로 해 둔 예약 설정이 없으면 관련 컬럼이 모두 비어 있다`() {
        val entity = ResourceMapper.toEntity(resource(ReservationRuleSchedule(current)))

        assertNull(entity.nextUnitMinutes)
        assertNull(entity.nextOpensAt)
        assertNull(entity.nextClosesAt)
        assertNull(entity.nextRuleFrom)
        assertEquals(ReservationRuleSchedule(current), ResourceMapper.toDomain(entity).schedule)
    }

    @Test
    fun `바꾸기로 해 둔 예약 설정이 일부만 저장되어 있으면 도메인 객체로 바꾸지 않는다`() {
        val entity = ResourceMapper.toEntity(resource(ReservationRuleSchedule(current, next)))
        entity.nextOpensAt = null

        assertFailsWith<IllegalStateException> { ResourceMapper.toDomain(entity) }
    }

    @Test
    fun `아직 저장하지 않은 자원의 엔티티에는 ID가 없다`() {
        assertNull(ResourceMapper.toEntity(Resource(TenantId("acme"), "회의실 A")).id)
    }
}
