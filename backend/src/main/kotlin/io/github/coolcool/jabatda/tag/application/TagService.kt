package io.github.coolcool.jabatda.tag.application

import io.github.coolcool.jabatda.common.application.NotFoundException
import io.github.coolcool.jabatda.common.domain.Actor
import io.github.coolcool.jabatda.common.domain.TagDeleted
import io.github.coolcool.jabatda.common.domain.TagId
import io.github.coolcool.jabatda.common.domain.TagTarget
import io.github.coolcool.jabatda.common.domain.TenantDeleted
import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.tag.domain.Tag
import io.github.coolcool.jabatda.tag.domain.TagColor
import io.github.coolcool.jabatda.tag.domain.TagRegistrar
import io.github.coolcool.jabatda.tag.domain.TagRepository
import org.springframework.context.ApplicationEventPublisher
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

data class TagResult(val id: TagId, val name: String, val color: TagColor)

/** [color]가 `null`이면 기본 색(`GRAY`)으로 만든다. */
data class CreateTagCommand(
    val by: Actor,
    val tenantId: TenantId,
    val target: TagTarget,
    val name: String,
    val color: TagColor?,
)

/** [color]가 `null`이면 색은 그대로 둔다. */
data class UpdateTagCommand(
    val by: Actor,
    val tenantId: TenantId,
    val tagId: TagId,
    val name: String,
    val color: TagColor?,
)

data class DeleteTagCommand(val by: Actor, val tenantId: TenantId, val tagId: TagId)

@Service
class TagService(
    private val tagRepository: TagRepository,
    private val tagRegistrar: TagRegistrar,
    private val events: ApplicationEventPublisher,
) {
    /** [target]이 `null`이면 두 용도의 태그를 모두 돌려준다. 만든 순서다. */
    @Transactional(readOnly = true)
    fun list(tenantId: TenantId, target: TagTarget?): List<TagResult> {
        val targets = if (target != null) listOf(target) else TagTarget.entries
        return targets
            .flatMap { tagRepository.findAllByTenantIdAndTarget(tenantId, it) }
            .sortedBy { it.id.value }
            .map { it.toResult() }
    }

    @Transactional
    fun create(command: CreateTagCommand): TagResult =
        tagRegistrar
            .create(command.by, command.tenantId, command.target, command.name, command.color ?: TagColor.GRAY)
            .toResult()

    /** 이름과 색을 바꾼다. */
    @Transactional
    fun update(command: UpdateTagCommand): TagResult {
        val tag = find(command.tenantId, command.tagId)
        tagRegistrar.rename(command.by, tag, command.name)
        command.color?.let { tagRegistrar.changeColor(command.by, tag, it) }
        return tagRepository.save(tag).toResult()
    }

    /** 태그를 삭제한다. 그 태그를 붙이고 있던 자원과 구성원에서도 같은 트랜잭션에서 떼어진다. */
    @Transactional
    fun delete(command: DeleteTagCommand) {
        val tag = find(command.tenantId, command.tagId)
        command.by.requireCanManage(tag.tenantId)
        tagRepository.delete(tag)
        events.publishEvent(TagDeleted(tag.id))
    }

    private fun find(tenantId: TenantId, tagId: TagId): Tag =
        tagRepository.findById(tagId)?.takeIf { it.tenantId == tenantId } ?: throw NotFoundException()

    private fun Tag.toResult() = TagResult(id, name, color)
}

@Component
class TagEventListener(private val tagRepository: TagRepository) {
    /** 삭제된 tenant의 태그를 모두 지운다. 알린 쪽의 트랜잭션 안에서 돈다. */
    @EventListener
    fun on(event: TenantDeleted) {
        tagRepository.deleteAllByTenantId(event.tenantId)
    }
}
