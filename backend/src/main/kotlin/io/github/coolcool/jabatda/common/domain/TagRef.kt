package io.github.coolcool.jabatda.common.domain

/** 태그의 용도. 이 태그를 어디에 붙일 수 있는가를 뜻한다. */
enum class TagTarget {
    /** 자원용 */
    RESOURCE,

    /** 구성원용 */
    MEMBER,
}

/**
 * 태그를 붙이는 쪽(`Resource`, `Member`)이 붙여도 되는 태그인지 판단할 때 보는 값.
 * `Tag` 애그리거트를 객체로 넘기지 않기 위해 판단에 필요한 값만 담는다.
 */
data class TagRef(
    val id: TagId,
    val tenantId: TenantId,
    val target: TagTarget,
) {
    /** [tenantId]에 속하고 용도가 [target]인 태그가 아니면 예외를 던진다. */
    fun requireAttachableTo(tenantId: TenantId, target: TagTarget) {
        if (this.tenantId != tenantId) {
            throw TagNotAttachableException("다른 tenant의 태그는 붙일 수 없다.")
        }
        if (this.target != target) {
            throw TagNotAttachableException("용도가 ${this.target}인 태그는 ${target}에 붙일 수 없다.")
        }
    }
}
