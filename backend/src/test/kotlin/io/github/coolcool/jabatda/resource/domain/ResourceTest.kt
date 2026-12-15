package io.github.coolcool.jabatda.resource.domain

import io.github.coolcool.jabatda.common.domain.InvalidValueException
import io.github.coolcool.jabatda.common.domain.ReservationRule
import io.github.coolcool.jabatda.common.domain.TagId
import io.github.coolcool.jabatda.common.domain.TagNotAttachableException
import io.github.coolcool.jabatda.common.domain.TagRef
import io.github.coolcool.jabatda.common.domain.TagTarget
import io.github.coolcool.jabatda.common.domain.TenantId
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ResourceTest {

    private val tenantId = TenantId("acme")
    private val seoul = ZoneId.of("Asia/Seoul")
    private val today = LocalDate.of(2026, 12, 14)
    private fun at(date: LocalDate, hour: Int, minute: Int) =
        LocalDateTime.of(date, LocalTime.of(hour, minute)).atZone(seoul).toInstant()
    private fun resource() = Resource(tenantId, "회의실 A", "3층 창가")
    private fun resourceTag(id: Long) = TagRef(TagId(id), tenantId, TagTarget.RESOURCE)

    @Test
    fun `새 자원은 활성이고 예약을 받는다`() {
        val resource = resource()

        assertEquals(ResourceStatus.ACTIVE, resource.status)
        assertTrue(resource.isReservable)
    }

    @Test
    fun `비활성 자원은 예약을 받지 않고 다시 활성으로 바꿀 수 있다`() {
        val resource = resource()

        resource.deactivate()
        assertFalse(resource.isReservable)

        resource.activate()
        assertTrue(resource.isReservable)
    }

    @Test
    fun `이름은 비어 있을 수 없고 설명은 비어 있어도 된다`() {
        assertFailsWith<InvalidValueException> { Resource(tenantId, " ") }
        assertEquals("", Resource(tenantId, "빔프로젝터").description)
        assertFailsWith<InvalidValueException> {
            Resource(tenantId, "회의실", "가".repeat(Resource.DESCRIPTION_MAX_LENGTH + 1))
        }
    }

    @Test
    fun `이름과 설명을 바꿀 수 있다`() {
        val resource = resource()

        resource.changeInfo(" 회의실 B ", "")

        assertEquals("회의실 B", resource.name)
        assertEquals("", resource.description)
    }

    @Test
    fun `자원용 태그만 붙일 수 있다`() {
        val resource = resource()

        resource.replaceTags(listOf(resourceTag(1), resourceTag(2)))
        assertEquals(setOf(TagId(1), TagId(2)), resource.tagIds)

        assertFailsWith<TagNotAttachableException> {
            resource.replaceTags(listOf(TagRef(TagId(3), tenantId, TagTarget.MEMBER)))
        }
        assertFailsWith<TagNotAttachableException> {
            resource.replaceTags(listOf(TagRef(TagId(4), TenantId("other"), TagTarget.RESOURCE)))
        }
        assertEquals(setOf(TagId(1), TagId(2)), resource.tagIds)
    }

    @Test
    fun `새 자원의 예약 설정은 30분 단위에 하루 종일이다`() {
        val resource = resource()

        assertEquals(ReservationRule(30, LocalTime.MIDNIGHT, LocalTime.MIDNIGHT), resource.rule)
        assertNull(resource.nextRule)
        assertNull(resource.nextRuleFrom)
    }

    @Test
    fun `표시 순서는 1 이상이고 바꿀 수 있다`() {
        val resource = Resource(tenantId, "회의실 A", displayOrder = 3)

        resource.changeDisplayOrder(1)
        assertEquals(1, resource.displayOrder)

        assertFailsWith<InvalidValueException> { resource.changeDisplayOrder(0) }
        assertFailsWith<InvalidValueException> { Resource(tenantId, "회의실 B", displayOrder = 0) }
    }

    @Test
    fun `바꾼 예약 설정은 다음 날부터 적용된다`() {
        val resource = resource()
        val hourly = ReservationRule(60)

        resource.changeRule(hourly, today)

        assertEquals(ReservationRule(), resource.ruleOn(today))
        assertEquals(hourly, resource.ruleOn(today.plusDays(1)))
        assertEquals(hourly, resource.ruleOn(today.plusDays(30)))
        assertEquals(today.plusDays(1), resource.nextRuleFrom)
    }

    @Test
    fun `적용 전에 다시 바꾸면 바꾸기로 해 둔 설정만 갈아 끼운다`() {
        val resource = resource()
        resource.changeRule(ReservationRule(60), today)

        resource.changeRule(ReservationRule(120), today)

        assertEquals(ReservationRule(), resource.rule)
        assertEquals(ReservationRule(120), resource.nextRule)
        assertEquals(today.plusDays(1), resource.nextRuleFrom)
    }

    @Test
    fun `적용이 시작된 뒤에 다시 바꾸면 적용 중인 설정이 지금 설정이 된다`() {
        val resource = resource()
        resource.changeRule(ReservationRule(60), today)
        val later = today.plusDays(1)

        resource.changeRule(ReservationRule(120), later)

        assertEquals(ReservationRule(60), resource.rule)
        assertEquals(ReservationRule(60), resource.ruleOn(later))
        assertEquals(ReservationRule(120), resource.ruleOn(later.plusDays(1)))
    }

    @Test
    fun `적용 전에 지금 설정으로 되돌리면 바꾸기로 해 둔 설정이 없어진다`() {
        val resource = resource()
        resource.changeRule(ReservationRule(60), today)

        resource.changeRule(ReservationRule(), today)

        assertNull(resource.nextRule)
        assertEquals(ReservationRule(), resource.ruleOn(today.plusDays(1)))
    }

    @Test
    fun `미리 보기는 자원을 바꾸지 않는다`() {
        val resource = resource()

        val preview = resource.previewRuleChange(ReservationRule(60), today)

        assertEquals(ReservationRule(60), preview.on(today.plusDays(1)))
        assertNull(resource.nextRule)
    }

    @Test
    fun `설정이 바뀌는 날을 걸친 예약은 칸마다 그 칸이 시작하는 날의 설정으로 검사한다`() {
        val resource = resource()
        resource.changeRule(ReservationRule(60), today)
        val tomorrow = today.plusDays(1)

        // 오늘은 30분 칸, 내일은 1시간 칸이다.
        assertTrue(resource.accepts(at(today, 23, 30), at(tomorrow, 1, 0), seoul))
        assertFalse(resource.accepts(at(today, 23, 30), at(tomorrow, 0, 30), seoul))
        assertTrue(resource.accepts(at(today, 22, 30), at(today, 23, 0), seoul))
        assertFalse(resource.accepts(at(tomorrow, 0, 30), at(tomorrow, 1, 30), seoul))
    }

    @Test
    fun `삭제된 태그를 뗀다`() {
        val resource = resource()
        resource.replaceTags(listOf(resourceTag(1), resourceTag(2)))

        resource.removeTag(TagId(1))

        assertEquals(setOf(TagId(2)), resource.tagIds)
    }
}
