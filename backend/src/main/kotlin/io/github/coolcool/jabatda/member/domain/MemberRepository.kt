package io.github.coolcool.jabatda.member.domain

import io.github.coolcool.jabatda.common.domain.MemberId
import io.github.coolcool.jabatda.common.domain.MemberRole
import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.common.domain.UserId

interface MemberRepository {
    /** 없으면 `null`. */
    fun findById(id: MemberId): Member?

    /** 그 사용자의 구성원 정보. 전체 관리자처럼 tenant에 속하지 않은 사용자면 `null`. */
    fun findByUserId(userId: UserId): Member?

    /** 그 tenant에서 역할이 [role]인 구성원의 수. */
    fun countByTenantIdAndRole(tenantId: TenantId, role: MemberRole): Long

    /** 저장하고, ID가 발급된 객체를 돌려준다. */
    fun save(member: Member): Member

    fun delete(member: Member)
}
