package io.github.coolcool.jabatda.tag.domain

import io.github.coolcool.jabatda.common.domain.DisplayName
import io.github.coolcool.jabatda.common.domain.TagId
import io.github.coolcool.jabatda.common.domain.TagRef
import io.github.coolcool.jabatda.common.domain.TagTarget
import io.github.coolcool.jabatda.common.domain.TenantId

/**
 * 태그. 자원이나 구성원에 붙이는 이름표이며 필터링에 쓴다.
 *
 * 이름과 용도와 색만 알고 어디에 붙어 있는지는 모른다. 붙어 있다는 사실은 붙는 쪽(`Resource`, `Member`)이 `tagIds`로 기억한다.
 * `(tenantId, target, name)` 조합은 유일하다.
 */
class Tag private constructor(
    id: TagId,
    tenantId: TenantId,
    target: TagTarget,
    name: String,
    color: TagColor,
) {
    constructor(tenantId: TenantId, target: TagTarget, name: String, color: TagColor = TagColor.GRAY) :
        this(TagId(0), tenantId, target, name, color)

    val id: TagId = id

    val tenantId: TenantId = tenantId

    /** 이 태그를 어디에 붙일 수 있는가. 만든 뒤에는 바뀌지 않는다. */
    val target: TagTarget = target

    var name: String = normalizeName(name)
        private set

    var color: TagColor = color
        private set

    fun rename(name: String) {
        this.name = normalizeName(name)
    }

    fun changeColor(color: TagColor) {
        this.color = color
    }

    /** 붙이는 쪽이 붙여도 되는 태그인지 판단할 때 쓰는 값. */
    fun toRef(): TagRef = TagRef(id, tenantId, target)

    override fun equals(other: Any?): Boolean =
        this === other || (other is Tag && id.value != 0L && id == other.id)

    override fun hashCode(): Int = Tag::class.hashCode()

    companion object {
        const val NAME_MAX_LENGTH = 30

        /** 앞뒤 공백을 뗀 이름을 돌려준다. 비어 있거나 너무 길면 예외를 던진다. */
        fun normalizeName(name: String): String = DisplayName.normalize(name, NAME_MAX_LENGTH, "태그 이름")

        /**
         * 저장되어 있던 값으로 되살린다. 리포지토리 구현만 쓴다.
         * 새로 만드는 것이 아니므로 권한이나 유일성 같은 생성 규칙은 다시 검사하지 않는다.
         */
        fun restore(id: TagId, tenantId: TenantId, target: TagTarget, name: String, color: TagColor): Tag =
            Tag(id, tenantId, target, name, color)
    }
}
