package io.github.coolcool.jabatda.reservation.infrastructure

import io.github.coolcool.jabatda.common.application.TenantDirectory
import io.github.coolcool.jabatda.common.domain.MemberId
import io.github.coolcool.jabatda.common.domain.ReservationId
import io.github.coolcool.jabatda.common.domain.ReservationRule
import io.github.coolcool.jabatda.common.domain.ReservationRuleSchedule
import io.github.coolcool.jabatda.common.domain.ResourceId
import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.reservation.application.ReservationQueries
import io.github.coolcool.jabatda.reservation.application.ReservationView
import io.github.coolcool.jabatda.reservation.application.ResourceCatalog
import io.github.coolcool.jabatda.reservation.application.RuleChangePreview
import io.github.coolcool.jabatda.reservation.domain.ReservableResource
import io.github.coolcool.jabatda.reservation.domain.ReservationRegistrar
import io.github.coolcool.jabatda.reservation.domain.ReservationRepository
import io.github.coolcool.jabatda.reservation.domain.ReservationRuleEnforcer
import io.github.coolcool.jabatda.resource.domain.Resource
import io.github.coolcool.jabatda.resource.domain.ResourceRepository
import io.github.coolcool.jabatda.resource.domain.ResourceStatus
import jakarta.persistence.EntityManager
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.stereotype.Component
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Configuration
class ReservationContextConfig {
    @Bean
    fun reservationRegistrar(reservationRepository: ReservationRepository) =
        ReservationRegistrar(reservationRepository)

    @Bean
    fun reservationRuleEnforcer(reservationRepository: ReservationRepository) =
        ReservationRuleEnforcer(reservationRepository)
}

/**
 * 예약 판단에 필요한 자원의 값을 `resource` 컨텍스트에서 읽어 `reservation` 컨텍스트의 타입으로 바꾼다.
 * 자원이 속한 tenant의 시간대는 `tenant` 컨텍스트에서 읽는다.
 */
@Component
class ResourceCatalogAdapter(
    private val resourceRepository: ResourceRepository,
    private val tenantDirectory: TenantDirectory,
    private val clock: Clock,
) : ResourceCatalog {
    override fun find(resourceId: ResourceId): ReservableResource? =
        resourceRepository.findById(resourceId)?.let { toReservable(it, it.schedule) }

    override fun findForUpdate(resourceId: ResourceId): ReservableResource? =
        resourceRepository.findByIdForUpdate(resourceId)?.let { toReservable(it, it.schedule) }

    /** "오늘"은 그 tenant의 시간대로 읽는다. 바꾼 설정은 그다음 날부터 적용된다. */
    override fun previewRuleChange(resourceId: ResourceId, newRule: ReservationRule): RuleChangePreview? {
        val resource = resourceRepository.findById(resourceId) ?: return null
        val timezone = timezoneOf(resource) ?: return null
        val today = LocalDate.now(clock.withZone(timezone))
        val changed = toReservable(resource, resource.previewRuleChange(newRule, today)) ?: return null
        return RuleChangePreview(changed, today.plusDays(1))
    }

    private fun toReservable(resource: Resource, schedule: ReservationRuleSchedule): ReservableResource? {
        val timezone = timezoneOf(resource) ?: return null
        return ReservableResource(resource.id, resource.tenantId, resource.isReservable, schedule, timezone)
    }

    private fun timezoneOf(resource: Resource): ZoneId? = tenantDirectory.find(resource.tenantId)?.timezone
}

/**
 * 예약 목록을 자원 이름, 예약한 사람 이름과 함께 한 번의 쿼리로 읽는다.
 * 화면에 보여 주기 위한 조회라서 다른 컨텍스트의 테이블(`resource`, `member`, `users`)을 직접 읽는다.
 */
@Component
class JpaReservationQueries(private val entityManager: EntityManager) : ReservationQueries {
    override fun findAllOverlapping(tenantId: TenantId, from: Instant, to: Instant): List<ReservationView> =
        entityManager.createQuery(
            // 구간은 시작을 포함하고 끝을 포함하지 않으므로 두 비교 모두 등호가 없다.
            "$SELECT and r.tenantId = :tenantId and res.status = :active " +
                "and r.startAt < :to and r.endAt > :from $ORDER",
            Array<Any>::class.java,
        )
            .setParameter("tenantId", tenantId.value)
            .setParameter("active", ResourceStatus.ACTIVE)
            .setParameter("from", from)
            .setParameter("to", to)
            .resultList
            .map(::toView)

    override fun findAllByMemberId(memberId: MemberId): List<ReservationView> =
        entityManager.createQuery("$SELECT and r.memberId = :memberId $ORDER", Array<Any>::class.java)
            .setParameter("memberId", memberId.value)
            .resultList
            .map(::toView)

    override fun findById(id: ReservationId): ReservationView? =
        entityManager.createQuery("$SELECT and r.id = :id", Array<Any>::class.java)
            .setParameter("id", id.value)
            .resultList
            .map(::toView)
            .firstOrNull()

    private fun toView(row: Array<Any>): ReservationView =
        ReservationView(ReservationMapper.toDomain(row[0] as ReservationJpaEntity), row[1] as String, row[2] as String)

    private companion object {
        const val SELECT =
            "select r, res.name, u.name from ReservationJpaEntity r, ResourceJpaEntity res, MemberJpaEntity m, " +
                "UserJpaEntity u where r.resourceId = res.id and r.memberId = m.id and m.userId = u.id"
        const val ORDER = "order by r.startAt, r.id"
    }
}
