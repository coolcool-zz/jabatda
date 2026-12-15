package io.github.coolcool.jabatda.common.domain

/** tenant 안에서의 역할. */
enum class MemberRole {
    /** tenant 관리자 */
    ADMIN,

    /** 일반 사용자 */
    MEMBER,
}

/**
 * 요청자. 지금 이 요청을 보낸 사람과 그 권한이다.
 * 저장되는 데이터가 아니라 요청마다 만들어지는 값이다.
 */
sealed interface Actor {
    val userId: UserId

    /** 이 요청자가 해당 tenant의 설정(자원, 구성원, 태그, 예약)을 관리할 수 있는가. */
    fun canManage(tenantId: TenantId): Boolean

    /** 해당 tenant를 관리할 수 없으면 예외를 던진다. */
    fun requireCanManage(tenantId: TenantId) {
        if (!canManage(tenantId)) {
            throw PermissionDeniedException("이 tenant를 관리할 권한이 없다.")
        }
    }

    /** 전체 관리자가 아니면 예외를 던진다. */
    fun requireSystemAdmin() {
        if (this !is SystemAdmin) {
            throw PermissionDeniedException("전체 관리자만 할 수 있다.")
        }
    }

    /**
     * 전체 관리자. tenant에 속하지 않으며 모든 tenant를 관리할 수 있다.
     * [selectedTenantId]는 이번 요청에서 다루기로 고른 tenant이고, 저장되는 상태가 아니다.
     */
    data class SystemAdmin(
        override val userId: UserId,
        val selectedTenantId: TenantId? = null,
    ) : Actor {
        override fun canManage(tenantId: TenantId): Boolean = true
    }

    /** tenant에 속한 구성원. tenant 관리자이거나 일반 사용자다. */
    data class TenantMember(
        override val userId: UserId,
        val tenantId: TenantId,
        val memberId: MemberId,
        val role: MemberRole,
    ) : Actor {
        override fun canManage(tenantId: TenantId): Boolean =
            this.tenantId == tenantId && role == MemberRole.ADMIN
    }
}
