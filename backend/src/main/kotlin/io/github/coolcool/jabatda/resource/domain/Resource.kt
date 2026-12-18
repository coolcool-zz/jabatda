package io.github.coolcool.jabatda.resource.domain

import io.github.coolcool.jabatda.common.domain.DisplayName
import io.github.coolcool.jabatda.common.domain.InvalidValueException
import io.github.coolcool.jabatda.common.domain.ReservationRule
import io.github.coolcool.jabatda.common.domain.ReservationRuleSchedule
import io.github.coolcool.jabatda.common.domain.ResourceId
import io.github.coolcool.jabatda.common.domain.TagId
import io.github.coolcool.jabatda.common.domain.TagRef
import io.github.coolcool.jabatda.common.domain.TagTarget
import io.github.coolcool.jabatda.common.domain.TenantId
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class ResourceStatus {
    /** 활성. 예약을 받는다. */
    ACTIVE,

    /** 비활성. 예약을 받지 않고 일반 사용자의 목록에 나오지 않는다. */
    INACTIVE,
}

/**
 * 자원. 예약 대상이며 회의실, 장비 등 무엇이든 될 수 있다.
 *
 * 특정 자원 종류에만 해당하는 값(수용 인원, 층, 장비)은 두지 않는다. 그런 특성은 태그로 표현한다.
 * 자원마다 예약 설정(`ReservationRule`: 예약 단위 시간과 예약 가능 시간)을 가진다.
 * `ACTIVE`이고, 예약 시간이 예약 설정에 맞고, 그 시간에 다른 예약이 없으면 예약할 수 있다.
 *
 * 이름은 같은 tenant 안에서 겹쳐도 된다.
 */
class Resource private constructor(
    id: ResourceId,
    tenantId: TenantId,
    name: String,
    description: String,
    status: ResourceStatus,
    displayOrder: Int,
    schedule: ReservationRuleSchedule,
    tagIds: Set<TagId>,
) {
    constructor(
        tenantId: TenantId,
        name: String,
        description: String = "",
        displayOrder: Int = 1,
        rule: ReservationRule = ReservationRule(),
    ) : this(
        ResourceId(0),
        tenantId,
        name,
        description,
        ResourceStatus.ACTIVE,
        displayOrder,
        ReservationRuleSchedule(rule),
        emptySet(),
    )

    val id: ResourceId = id

    val tenantId: TenantId = tenantId

    var name: String = DisplayName.normalize(name, NAME_MAX_LENGTH, "자원 이름")
        private set

    /** 설명. 없으면 빈 문자열이다. */
    var description: String = normalizeDescription(description)
        private set

    var status: ResourceStatus = status
        private set

    /** 표시 순서. 관리자가 정하며, 예약 현황과 자원 목록이 이 값이 작은 것부터 보여 준다. 1부터 센다. */
    var displayOrder: Int = requireDisplayOrder(displayOrder)
        private set

    /** 지금의 예약 설정과, 바꾸기로 해 둔 예약 설정. */
    var schedule: ReservationRuleSchedule = schedule
        private set

    /** 지금 적용 중인 예약 설정. [nextRuleFrom]이 지났다면 실제로는 [nextRule]이 적용된다. [ruleOn]으로 읽는다. */
    val rule: ReservationRule
        get() = schedule.current

    /** 바꾸기로 해 둔 예약 설정. 없으면 `null`. */
    val nextRule: ReservationRule?
        get() = schedule.next?.rule

    /** [nextRule]이 적용되기 시작하는 날. 없으면 `null`. */
    val nextRuleFrom: LocalDate?
        get() = schedule.next?.from

    private val attachedTagIds: MutableSet<TagId> = tagIds.toMutableSet()

    /** 붙어 있는 태그들. */
    val tagIds: Set<TagId>
        get() = attachedTagIds.toSet()

    /** 예약을 받는가. */
    val isReservable: Boolean
        get() = status == ResourceStatus.ACTIVE

    fun changeInfo(name: String, description: String) {
        this.name = DisplayName.normalize(name, NAME_MAX_LENGTH, "자원 이름")
        this.description = normalizeDescription(description)
    }

    fun changeDisplayOrder(displayOrder: Int) {
        this.displayOrder = requireDisplayOrder(displayOrder)
    }

    /** [date]에 적용되는 예약 설정. */
    fun ruleOn(date: LocalDate): ReservationRule = schedule.on(date)

    /**
     * 예약 설정을 [newRule]로 바꾼다. 바꾼 설정은 [today]의 다음 날부터 적용된다.
     * [today]는 이 tenant의 시간대로 본 오늘이다.
     *
     * 호출한 쪽은 새 설정이 적용되는 날부터의 예약 가운데 새 설정에 맞지 않는 것을 지워야 한다.
     */
    fun changeRule(newRule: ReservationRule, today: LocalDate) {
        schedule = schedule.changedTo(newRule, today)
    }

    /** [changeRule]을 했을 때의 결과를 바꾸지 않고 돌려준다. 사라질 예약을 미리 셀 때 쓴다. */
    fun previewRuleChange(newRule: ReservationRule, today: LocalDate): ReservationRuleSchedule =
        schedule.changedTo(newRule, today)

    /**
     * [start]~[end]가 예약 설정에 맞는 예약 시간인가. [timezone]은 이 tenant의 시간대다.
     * 칸마다 그 칸이 시작하는 날의 설정으로 검사한다.
     */
    fun accepts(start: Instant, end: Instant, timezone: ZoneId): Boolean = schedule.accepts(start, end, timezone)

    fun activate() {
        status = ResourceStatus.ACTIVE
    }

    /**
     * 비활성으로 바꾼다. 호출한 쪽은 이 자원의 `Reservation`을 모두 지워야 한다.
     */
    fun deactivate() {
        status = ResourceStatus.INACTIVE
    }

    /** 붙어 있는 태그를 [tags]로 바꾼다. 같은 tenant의 자원용 태그만 붙일 수 있다. */
    fun replaceTags(tags: Collection<TagRef>) {
        tags.forEach { it.requireAttachableTo(tenantId, TagTarget.RESOURCE) }
        attachedTagIds.clear()
        tags.mapTo(attachedTagIds) { it.id }
    }

    /** 태그가 삭제되었을 때 그 태그를 뗀다. 붙어 있지 않았으면 아무 일도 없다. */
    fun removeTag(tagId: TagId) {
        attachedTagIds.remove(tagId)
    }

    override fun equals(other: Any?): Boolean =
        this === other || (other is Resource && id.value != 0L && id == other.id)

    override fun hashCode(): Int = Resource::class.hashCode()

    companion object {
        const val NAME_MAX_LENGTH = 50
        const val DESCRIPTION_MAX_LENGTH = 1000

        /**
         * 저장되어 있던 값으로 되살린다. 리포지토리 구현만 쓴다.
         * 새로 만드는 것이 아니므로 권한이나 유일성 같은 생성 규칙은 다시 검사하지 않는다.
         */
        fun restore(
            id: ResourceId,
            tenantId: TenantId,
            name: String,
            description: String,
            status: ResourceStatus,
            displayOrder: Int,
            schedule: ReservationRuleSchedule,
            tagIds: Set<TagId>,
        ): Resource = Resource(id, tenantId, name, description, status, displayOrder, schedule, tagIds)

        private fun requireDisplayOrder(displayOrder: Int): Int {
            if (displayOrder < 1) {
                throw InvalidValueException("표시 순서는 1 이상이어야 한다.")
            }
            return displayOrder
        }

        private fun normalizeDescription(description: String): String {
            val trimmed = description.trim()
            if (trimmed.length > DESCRIPTION_MAX_LENGTH) {
                throw InvalidValueException("자원 설명은 ${DESCRIPTION_MAX_LENGTH}자를 넘을 수 없다.")
            }
            return trimmed
        }
    }
}
