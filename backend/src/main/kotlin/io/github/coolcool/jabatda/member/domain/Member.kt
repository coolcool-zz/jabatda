package io.github.coolcool.jabatda.member.domain

import io.github.coolcool.jabatda.common.domain.MemberId
import io.github.coolcool.jabatda.common.domain.MemberRole
import io.github.coolcool.jabatda.common.domain.TagId
import io.github.coolcool.jabatda.common.domain.TagRef
import io.github.coolcool.jabatda.common.domain.TagTarget
import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.common.domain.UserId

/**
 * 구성원. 어떤 사용자가 어떤 tenant에 속해 있다는 사실이며, tenant 안에서의 역할과 태그를 가진다.
 *
 * 사용자 한 명은 `Member`를 하나만 가진다(`userId` 유니크). `Member`만 따로 지우지 않으며,
 * 구성원을 내보내는 것은 계정을 삭제하는 것과 같다.
 */
class Member private constructor(
    id: MemberId,
    tenantId: TenantId,
    userId: UserId,
    role: MemberRole,
    tagIds: Set<TagId>,
) {
    constructor(tenantId: TenantId, userId: UserId, role: MemberRole) :
        this(MemberId(0), tenantId, userId, role, emptySet())

    val id: MemberId = id

    val tenantId: TenantId = tenantId

    val userId: UserId = userId

    var role: MemberRole = role
        private set

    private val attachedTagIds: MutableSet<TagId> = tagIds.toMutableSet()

    /** 붙어 있는 태그들. */
    val tagIds: Set<TagId>
        get() = attachedTagIds.toSet()

    val isAdmin: Boolean
        get() = role == MemberRole.ADMIN

    /**
     * 역할을 바꾼다. tenant의 마지막 `ADMIN`의 역할은 바꿀 수 없는데,
     * 그 판단은 다른 구성원을 함께 봐야 하므로 도메인 서비스가 먼저 확인한다.
     */
    fun changeRole(role: MemberRole) {
        this.role = role
    }

    /** 붙어 있는 태그를 [tags]로 바꾼다. 같은 tenant의 구성원용 태그만 붙일 수 있다. */
    fun replaceTags(tags: Collection<TagRef>) {
        tags.forEach { it.requireAttachableTo(tenantId, TagTarget.MEMBER) }
        attachedTagIds.clear()
        tags.mapTo(attachedTagIds) { it.id }
    }

    /** 태그가 삭제되었을 때 그 태그를 뗀다. 붙어 있지 않았으면 아무 일도 없다. */
    fun removeTag(tagId: TagId) {
        attachedTagIds.remove(tagId)
    }

    override fun equals(other: Any?): Boolean =
        this === other || (other is Member && id.value != 0L && id == other.id)

    override fun hashCode(): Int = Member::class.hashCode()

    companion object {
        /**
         * 저장되어 있던 값으로 되살린다. 리포지토리 구현만 쓴다.
         * 새로 만드는 것이 아니므로 권한이나 유일성 같은 생성 규칙은 다시 검사하지 않는다.
         */
        fun restore(id: MemberId, tenantId: TenantId, userId: UserId, role: MemberRole, tagIds: Set<TagId>): Member =
            Member(id, tenantId, userId, role, tagIds)
    }
}
