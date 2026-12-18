package io.github.coolcool.jabatda.member.domain

import io.github.coolcool.jabatda.common.domain.TagId
import io.github.coolcool.jabatda.common.domain.MemberId
import io.github.coolcool.jabatda.common.domain.MemberRole
import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.common.domain.UserId

interface MemberRepository {
    /** 없으면 `null`. */
    fun findById(id: MemberId): Member?

    /** 그 사용자의 구성원 정보. 전체 관리자처럼 tenant에 속하지 않은 사용자면 `null`. */
    fun findByUserId(userId: UserId): Member?

    /**
     * 그 tenant에서 역할이 [role]인 구성원의 수.
     * 센 구성원들을 트랜잭션이 끝날 때까지 잠근다. "관리자가 한 명 이상 남아야 한다"처럼
     * 이 수를 보고 판단하는 변경이 동시에 들어와도 한 번에 하나씩만 진행되게 하기 위해서다.
     */
    fun countByTenantIdAndRole(tenantId: TenantId, role: MemberRole): Long

    /** 저장하고, ID가 발급된 객체를 돌려준다. */
    fun save(member: Member): Member

    fun delete(member: Member)

    /** 그 tenant의 구성원 전부. ID 순이다. */
    fun findAllByTenantId(tenantId: TenantId): List<Member>

    /** 그 태그가 붙어 있는 구성원 전부. */
    fun findAllByTagId(tagId: TagId): List<Member>
}
