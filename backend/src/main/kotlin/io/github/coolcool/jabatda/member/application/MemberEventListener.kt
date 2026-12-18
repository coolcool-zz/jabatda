package io.github.coolcool.jabatda.member.application

import io.github.coolcool.jabatda.common.domain.TagDeleted
import io.github.coolcool.jabatda.common.domain.TenantDeleted
import io.github.coolcool.jabatda.member.domain.InvitationRepository
import io.github.coolcool.jabatda.member.domain.MemberRepository
import io.github.coolcool.jabatda.member.domain.RefreshTokenRepository
import io.github.coolcool.jabatda.member.domain.UserRepository
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component

/** 다른 컨텍스트에서 일어난 일에 맞춰 구성원 쪽 데이터를 정리한다. 알린 쪽의 트랜잭션 안에서 돈다. */
@Component
class MemberEventListener(
    private val memberRepository: MemberRepository,
    private val userRepository: UserRepository,
    private val refreshTokenRepository: RefreshTokenRepository,
    private val invitationRepository: InvitationRepository,
) {
    /** 삭제된 태그를 구성원에게서 뗀다. */
    @EventListener
    fun on(event: TagDeleted) {
        memberRepository.findAllByTagId(event.tagId).forEach {
            it.removeTag(event.tagId)
            memberRepository.save(it)
        }
    }

    /** 삭제된 tenant의 구성원 계정과 구성원 초대를 모두 지운다. 계정은 한 tenant에만 속하므로 함께 사라진다. */
    @EventListener
    fun on(event: TenantDeleted) {
        val members = memberRepository.findAllByTenantId(event.tenantId)
        val users = userRepository.findAllByIds(members.map { it.userId })
        members.forEach {
            refreshTokenRepository.deleteAllByUserId(it.userId)
            memberRepository.delete(it)
        }
        users.forEach(userRepository::delete)
        invitationRepository.deleteAllByTenantId(event.tenantId)
    }
}
