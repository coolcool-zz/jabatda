package io.github.coolcool.jabatda.common.application

import io.github.coolcool.jabatda.common.domain.Actor
import io.github.coolcool.jabatda.common.domain.MemberId
import io.github.coolcool.jabatda.common.domain.MemberRole
import io.github.coolcool.jabatda.common.domain.TagId
import io.github.coolcool.jabatda.common.domain.TagRef
import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.common.domain.UserId
import java.time.ZoneId

/** 요청자가 속한 tenant와 그 안에서의 역할. */
data class Membership(
    val tenantId: TenantId,
    val memberId: MemberId,
    val role: MemberRole,
)

/**
 * 지금 이 요청을 보낸, 로그인한 사람. 요청마다 접근 토큰의 사용자 ID로 DB에서 다시 읽는다.
 * 그래서 역할이 바뀌거나 계정이 삭제되면 다음 요청부터 바로 반영된다.
 */
data class Caller(
    val userId: UserId,
    val loginId: String,
    val name: String,
    val email: String,
    val systemAdmin: Boolean,
    val mustChangePassword: Boolean,
    /** 전체 관리자는 tenant에 속하지 않으므로 `null`이다. */
    val membership: Membership?,
) {
    /** tenant를 고르지 않은 요청(내 계정, 전체 관리자 기능)에서의 요청자. */
    val actor: Actor
        get() = actorOf(null)

    /** 이 요청자가 그 tenant를 볼 수 있는가. 전체 관리자는 모든 tenant를, 구성원은 자기 tenant만 본다. */
    fun canSee(tenantId: TenantId): Boolean = systemAdmin || membership?.tenantId == tenantId

    /** [tenantId]를 다루는 요청에서의 요청자. */
    fun actorIn(tenantId: TenantId): Actor = actorOf(tenantId)

    private fun actorOf(selectedTenantId: TenantId?): Actor {
        if (membership != null && !systemAdmin) {
            return Actor.TenantMember(userId, membership.tenantId, membership.memberId, membership.role)
        }
        return Actor.SystemAdmin(userId, selectedTenantId)
    }
}

/** 접근 토큰에 담긴 사용자 ID로 요청자를 읽는다. 구현은 `member` 컨텍스트가 한다. */
interface CallerLoader {
    /** 그 사용자가 없으면(계정이 삭제되었으면) `null`. */
    fun load(userId: UserId): Caller?
}

/** 다른 컨텍스트가 알아야 하는 tenant의 값. */
data class TenantInfo(
    val id: TenantId,
    val name: String,
    val timezone: ZoneId,
)

/** tenant를 ID로 찾는다. 구현은 `tenant` 컨텍스트가 한다. */
interface TenantDirectory {
    /** 없으면 `null`. */
    fun find(id: TenantId): TenantInfo?
}

/**
 * `/api/tenants/{tenantId}/...` 요청이 다루는 tenant와 요청자.
 * 요청자가 볼 수 있는 tenant일 때만 만들어진다.
 */
data class TenantScope(
    val tenant: TenantInfo,
    val caller: Caller,
) {
    val tenantId: TenantId
        get() = tenant.id

    val actor: Actor
        get() = caller.actorIn(tenant.id)
}

/** 붙이려는 태그들을 ID로 찾는다. 구현은 `tag` 컨텍스트가 한다. */
interface TagRefFinder {
    /** [ids]의 태그를 모두 돌려준다. 하나라도 없으면 `TagNotAttachableException`을 던진다. */
    fun findAll(ids: Collection<TagId>): List<TagRef>
}
