package io.github.coolcool.jabatda.resource.application

import io.github.coolcool.jabatda.common.application.NotFoundException
import io.github.coolcool.jabatda.common.application.TagRefFinder
import io.github.coolcool.jabatda.common.application.TenantInfo
import io.github.coolcool.jabatda.common.domain.Actor
import io.github.coolcool.jabatda.common.domain.ReservationRule
import io.github.coolcool.jabatda.common.domain.ResourceClosed
import io.github.coolcool.jabatda.common.domain.ResourceId
import io.github.coolcool.jabatda.common.domain.ResourceRuleChanged
import io.github.coolcool.jabatda.common.domain.TagDeleted
import io.github.coolcool.jabatda.common.domain.TagId
import io.github.coolcool.jabatda.common.domain.TenantDeleted
import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.resource.domain.Resource
import io.github.coolcool.jabatda.resource.domain.ResourceOrderIncompleteException
import io.github.coolcool.jabatda.resource.domain.ResourceRegistrar
import io.github.coolcool.jabatda.resource.domain.ResourceRepository
import org.springframework.context.ApplicationEventPublisher
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.LocalDate

data class ResourceResult(
    val id: ResourceId,
    val name: String,
    val description: String,
    val displayOrder: Int,
    val active: Boolean,
    val tagIds: Set<TagId>,
    val rule: ReservationRule,
    val nextRule: ReservationRule?,
    val nextRuleFrom: LocalDate?,
)

/** [includeInactive]가 참이면 비활성 자원도 돌려준다. 그 tenant를 관리할 수 있어야 한다. */
data class ListResourcesQuery(val by: Actor, val tenantId: TenantId, val includeInactive: Boolean)

data class CreateResourceCommand(
    val by: Actor,
    val tenantId: TenantId,
    val name: String,
    val description: String,
    val tagIds: List<TagId>,
    val rule: ReservationRule,
)

/** [tenant]의 시간대로 "오늘"을 정한다. 바꾼 예약 설정은 그다음 날부터 적용된다. */
data class UpdateResourceCommand(
    val by: Actor,
    val tenant: TenantInfo,
    val resourceId: ResourceId,
    val name: String,
    val description: String,
    val tagIds: List<TagId>,
    val rule: ReservationRule,
)

data class ResourceTarget(val by: Actor, val tenantId: TenantId, val resourceId: ResourceId)

data class SetResourceActiveCommand(val target: ResourceTarget, val active: Boolean)

/** [resourceIds]는 그 tenant의 자원 전부를 보여 줄 순서대로 담는다. */
data class ReorderResourcesCommand(val by: Actor, val tenantId: TenantId, val resourceIds: List<ResourceId>)

/**
 * 자원 관리. 자원을 바꾸는 유스케이스는 자원을 잠그고 읽는다.
 * 같은 자원에 대한 예약도 그 자원을 잠그므로, 자원 변경과 예약이 동시에 들어와도 한 번에 하나씩 진행된다.
 */
@Service
class ResourceService(
    private val resourceRepository: ResourceRepository,
    private val resourceRegistrar: ResourceRegistrar,
    private val tagRefFinder: TagRefFinder,
    private val events: ApplicationEventPublisher,
    private val clock: Clock,
) {
    /** 표시 순서대로 돌려준다. */
    @Transactional(readOnly = true)
    fun list(query: ListResourcesQuery): List<ResourceResult> {
        if (query.includeInactive) {
            query.by.requireCanManage(query.tenantId)
        }
        return resourceRepository.findAllByTenantId(query.tenantId)
            .filter { query.includeInactive || it.isReservable }
            .map { it.toResult() }
    }

    @Transactional
    fun create(command: CreateResourceCommand): ResourceResult {
        val resource = resourceRegistrar.create(
            command.by, command.tenantId, command.name, command.description, command.rule,
        )
        resource.replaceTags(tagRefFinder.findAll(command.tagIds))
        return resourceRepository.save(resource).toResult()
    }

    /** 이름, 설명, 태그, 예약 설정을 바꾼다. 새 예약 설정에 맞지 않게 된 예약은 같은 트랜잭션에서 사라진다. */
    @Transactional
    fun update(command: UpdateResourceCommand): ResourceResult {
        val resource = findForUpdate(command.tenant.id, command.resourceId)
        command.by.requireCanManage(resource.tenantId)
        val today = LocalDate.now(clock.withZone(command.tenant.timezone))
        resource.changeInfo(command.name, command.description)
        resource.replaceTags(tagRefFinder.findAll(command.tagIds))
        resource.changeRule(command.rule, today)
        val saved = resourceRepository.save(resource)
        events.publishEvent(
            ResourceRuleChanged(
                by = command.by,
                resourceId = saved.id,
                tenantId = saved.tenantId,
                schedule = saved.schedule,
                timezone = command.tenant.timezone,
                from = today.plusDays(1),
            ),
        )
        return saved.toResult()
    }

    /** 활성 여부를 바꾼다. 비활성으로 바꾸면 그 자원의 예약이 같은 트랜잭션에서 모두 사라진다. */
    @Transactional
    fun setActive(command: SetResourceActiveCommand): ResourceResult {
        val resource = findForUpdate(command.target.tenantId, command.target.resourceId)
        command.target.by.requireCanManage(resource.tenantId)
        if (command.active) {
            resource.activate()
        } else {
            resource.deactivate()
            events.publishEvent(ResourceClosed(resource.id))
        }
        return resourceRepository.save(resource).toResult()
    }

    /** 자원을 삭제한다. 그 자원의 예약도 같은 트랜잭션에서 모두 사라진다. */
    @Transactional
    fun delete(target: ResourceTarget) {
        val resource = findForUpdate(target.tenantId, target.resourceId)
        target.by.requireCanManage(resource.tenantId)
        resourceRepository.delete(resource)
        events.publishEvent(ResourceClosed(resource.id))
    }

    @Transactional
    fun reorder(command: ReorderResourcesCommand) {
        val resources = resourceRepository.findAllByTenantId(command.tenantId).associateBy { it.id }
        val ordered = command.resourceIds.map { resources[it] ?: throw ResourceOrderIncompleteException() }
        resourceRegistrar.reorder(command.by, command.tenantId, ordered)
        ordered.forEach(resourceRepository::save)
    }

    private fun findForUpdate(tenantId: TenantId, resourceId: ResourceId): Resource =
        resourceRepository.findByIdForUpdate(resourceId)?.takeIf { it.tenantId == tenantId }
            ?: throw NotFoundException()

    private fun Resource.toResult() =
        ResourceResult(id, name, description, displayOrder, isReservable, tagIds, rule, nextRule, nextRuleFrom)
}

/** 다른 컨텍스트에서 일어난 일에 맞춰 자원 쪽 데이터를 정리한다. 알린 쪽의 트랜잭션 안에서 돈다. */
@Component
class ResourceEventListener(private val resourceRepository: ResourceRepository) {
    /** 삭제된 태그를 자원에서 뗀다. */
    @EventListener
    fun on(event: TagDeleted) {
        resourceRepository.findAllByTagId(event.tagId).forEach {
            it.removeTag(event.tagId)
            resourceRepository.save(it)
        }
    }

    @EventListener
    fun on(event: TenantDeleted) {
        resourceRepository.deleteAllByTenantId(event.tenantId)
    }
}
