package io.github.coolcool.jabatda.tag.domain

import io.github.coolcool.jabatda.common.domain.Actor
import io.github.coolcool.jabatda.common.domain.DomainException
import io.github.coolcool.jabatda.common.domain.TagTarget
import io.github.coolcool.jabatda.common.domain.TenantId

/** 같은 tenant에 용도와 이름이 같은 태그가 이미 있다. */
class TagNameAlreadyUsedException : DomainException("같은 용도에 같은 이름의 태그가 이미 있다.")

/**
 * 태그를 만들고 이름과 색을 바꾼다. `(tenantId, target, name)`이 유일해야 한다는 규칙은
 * 다른 태그를 함께 봐야 하므로 도메인 서비스가 맡는다.
 *
 * 사전 조회만으로는 동시 요청에서 보장되지 않는다. DB의 유니크 제약이 최종 보장이다.
 */
class TagRegistrar(
    private val tagRepository: TagRepository,
) {
    fun create(by: Actor, tenantId: TenantId, target: TagTarget, name: String, color: TagColor = TagColor.GRAY): Tag {
        by.requireCanManage(tenantId)
        val tag = Tag(tenantId, target, name, color)
        requireNameUnused(tenantId, target, tag.name)
        return tagRepository.save(tag)
    }

    /** 이름을 바꾼다. 변경의 저장은 호출한 쪽이 한다. */
    fun rename(by: Actor, tag: Tag, name: String) {
        by.requireCanManage(tag.tenantId)
        val newName = Tag.normalizeName(name)
        if (newName == tag.name) {
            return
        }
        requireNameUnused(tag.tenantId, tag.target, newName)
        tag.rename(newName)
    }

    /** 색을 바꾼다. 변경의 저장은 호출한 쪽이 한다. */
    fun changeColor(by: Actor, tag: Tag, color: TagColor) {
        by.requireCanManage(tag.tenantId)
        tag.changeColor(color)
    }

    private fun requireNameUnused(tenantId: TenantId, target: TagTarget, name: String) {
        if (tagRepository.existsByTenantIdAndTargetAndName(tenantId, target, name)) {
            throw TagNameAlreadyUsedException()
        }
    }
}
