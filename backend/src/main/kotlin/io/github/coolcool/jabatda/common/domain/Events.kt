package io.github.coolcool.jabatda.common.domain

import java.time.LocalDate
import java.time.ZoneId

/*
 * 한 컨텍스트에서 일어난 일을 다른 컨텍스트에 알리는 도메인 이벤트.
 * 알리는 쪽은 누가 듣는지 모른다. 듣는 쪽은 같은 트랜잭션 안에서 자기 데이터를 정리한다.
 * 그래서 알린 쪽의 변경과 들은 쪽의 정리는 함께 반영되거나 함께 취소된다.
 */

/** 태그가 삭제되었다. 그 태그를 붙이고 있던 쪽은 태그를 뗀다. */
data class TagDeleted(val tagId: TagId)

/** 자원이 더는 예약을 받지 않게 되었다(삭제되었거나 비활성이 되었다). 그 자원의 예약은 모두 사라진다. */
data class ResourceClosed(val resourceId: ResourceId)

/**
 * 자원의 예약 설정이 저장되었다. [from]부터의 예약 가운데 [schedule]에 맞지 않는 것은 사라진다.
 * [by]는 설정을 바꾼 사람, [timezone]은 그 자원이 속한 tenant의 시간대다.
 */
data class ResourceRuleChanged(
    val by: Actor,
    val resourceId: ResourceId,
    val tenantId: TenantId,
    val schedule: ReservationRuleSchedule,
    val timezone: ZoneId,
    val from: LocalDate,
)

/** 구성원이 계정과 함께 삭제되었다. 그 구성원이 한 예약은 모두 사라진다. */
data class MemberRemoved(val memberId: MemberId)

/** tenant가 삭제되었다. 그 tenant에 속한 데이터는 모두 사라진다. */
data class TenantDeleted(val tenantId: TenantId)
