package io.github.coolcool.jabatda.resource.domain

import io.github.coolcool.jabatda.common.domain.Actor
import io.github.coolcool.jabatda.common.domain.DomainException
import io.github.coolcool.jabatda.common.domain.ReservationRule
import io.github.coolcool.jabatda.common.domain.TenantId

/** 표시 순서를 정하려고 넘긴 자원들이 그 tenant의 자원 전부가 아니다. 그 사이 자원이 추가되거나 삭제된 경우다. */
class ResourceOrderIncompleteException : DomainException("표시 순서는 그 tenant의 자원 전부를 한 번씩 넣어 정해야 한다.")

/**
 * 자원을 만들고 표시 순서를 정한다. 표시 순서는 같은 tenant의 다른 자원을 함께 봐야 하므로 도메인 서비스가 맡는다.
 */
class ResourceRegistrar(
    private val resourceRepository: ResourceRepository,
) {
    /** 자원을 만들어 저장한다. 새 자원은 표시 순서의 맨 뒤에 놓인다. 이름이 같은 자원이 있어도 된다. */
    fun create(
        by: Actor,
        tenantId: TenantId,
        name: String,
        description: String = "",
        rule: ReservationRule = ReservationRule(),
    ): Resource {
        by.requireCanManage(tenantId)
        val displayOrder = (resourceRepository.findMaxDisplayOrder(tenantId) ?: 0) + 1
        return resourceRepository.save(Resource(tenantId, name, description, displayOrder, rule))
    }

    /**
     * 표시 순서를 [ordered]의 순서대로 다시 매긴다. [ordered]는 그 tenant의 자원 전부를 한 번씩 담아야 한다.
     * 변경의 저장은 호출한 쪽이 한다.
     */
    fun reorder(by: Actor, tenantId: TenantId, ordered: List<Resource>) {
        by.requireCanManage(tenantId)
        val isWhole = ordered.all { it.tenantId == tenantId } &&
            ordered.map { it.id }.toSet().size == ordered.size &&
            ordered.size.toLong() == resourceRepository.countByTenantId(tenantId)
        if (!isWhole) {
            throw ResourceOrderIncompleteException()
        }
        ordered.forEachIndexed { index, resource -> resource.changeDisplayOrder(index + 1) }
    }
}
