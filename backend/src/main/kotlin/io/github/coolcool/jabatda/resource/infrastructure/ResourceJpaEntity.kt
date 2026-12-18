package io.github.coolcool.jabatda.resource.infrastructure

import io.github.coolcool.jabatda.resource.domain.ResourceStatus
import jakarta.persistence.CollectionTable
import jakarta.persistence.Column
import jakarta.persistence.ElementCollection
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.Table
import java.time.LocalDate
import java.time.LocalTime

/**
 * `resource` 테이블의 한 행과, 그 자원에 붙은 태그(`resource_tag`).
 *
 * 예약 설정은 따로 테이블을 두지 않고 이 행에 펼쳐 둔다. 지금 설정은 `unit_minutes`, `opens_at`, `closes_at`에,
 * 바꾸기로 해 둔 설정은 `next_`로 시작하는 네 컬럼에 둔다. 바꾸기로 해 둔 설정이 없으면 네 컬럼이 모두 `null`이다.
 */
@Entity
@Table(name = "resource")
class ResourceJpaEntity(
    /** DB가 발급한다. 아직 저장하지 않았으면 `null`. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    var id: Long? = null,

    @Column(name = "tenant_id")
    var tenantId: String,

    @Column(name = "name")
    var name: String,

    @Column(name = "description")
    var description: String,

    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    var status: ResourceStatus,

    @Column(name = "display_order")
    var displayOrder: Int,

    @Column(name = "unit_minutes")
    var unitMinutes: Int,

    @Column(name = "opens_at")
    var opensAt: LocalTime,

    @Column(name = "closes_at")
    var closesAt: LocalTime,

    @Column(name = "next_unit_minutes")
    var nextUnitMinutes: Int?,

    @Column(name = "next_opens_at")
    var nextOpensAt: LocalTime?,

    @Column(name = "next_closes_at")
    var nextClosesAt: LocalTime?,

    /** 바꾸기로 해 둔 설정이 적용되기 시작하는 날. */
    @Column(name = "next_rule_from")
    var nextRuleFrom: LocalDate?,

    /** 도메인 객체로 바꿀 때 항상 필요하므로 함께 읽는다. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "resource_tag", joinColumns = [JoinColumn(name = "resource_id")])
    @Column(name = "tag_id")
    var tagIds: MutableSet<Long> = mutableSetOf(),
)
