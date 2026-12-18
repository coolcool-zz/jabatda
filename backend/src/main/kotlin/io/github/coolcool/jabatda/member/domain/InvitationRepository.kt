package io.github.coolcool.jabatda.member.domain

import io.github.coolcool.jabatda.common.domain.TenantId

interface InvitationRepository {
    /** 없으면 `null`. 상태(만료, 폐기, 사용)와 상관없이 돌려준다. */
    fun findByToken(token: InvitationToken): Invitation?

    fun save(invitation: Invitation): Invitation

    /**
     * [findByToken]과 같지만 그 초대를 트랜잭션이 끝날 때까지 잠근다.
     * tenant 생성 초대가 동시에 두 번 수락되지 않게 수락할 때 쓴다.
     */
    fun findByTokenForUpdate(token: InvitationToken): Invitation?

    /** 그 tenant의 구성원 초대 전부. [tenantId]가 `null`이면 tenant 생성 초대 전부. 만든 순서다. */
    fun findAllByTenantId(tenantId: TenantId?): List<Invitation>

    /** 그 tenant의 구성원 초대를 모두 지운다. */
    fun deleteAllByTenantId(tenantId: TenantId)
}
