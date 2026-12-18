package io.github.coolcool.jabatda.member.application

import io.github.coolcool.jabatda.common.application.NotFoundException
import io.github.coolcool.jabatda.common.application.TagRefFinder
import io.github.coolcool.jabatda.common.domain.Actor
import io.github.coolcool.jabatda.common.domain.MemberId
import io.github.coolcool.jabatda.common.domain.MemberRemoved
import io.github.coolcool.jabatda.common.domain.MemberRole
import io.github.coolcool.jabatda.common.domain.TagId
import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.member.domain.AccountAdministration
import io.github.coolcool.jabatda.member.domain.Member
import io.github.coolcool.jabatda.member.domain.MemberRepository
import io.github.coolcool.jabatda.member.domain.User
import io.github.coolcool.jabatda.member.domain.UserRepository
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/** 구성원 한 명. [self]는 요청자 자신인가다. */
data class MemberResult(
    val id: MemberId,
    val loginId: String,
    val name: String,
    val email: String,
    val role: MemberRole,
    val tagIds: Set<TagId>,
    val locked: Boolean,
    val self: Boolean,
)

/** 어느 tenant의 어느 구성원에게 하는 일인가. */
data class MemberTarget(val by: Actor, val tenantId: TenantId, val memberId: MemberId)

data class ChangeMemberRoleCommand(val target: MemberTarget, val role: MemberRole)

data class ReplaceMemberTagsCommand(val target: MemberTarget, val tagIds: List<TagId>)

/** tenant 관리자가 구성원에게 하는 일. */
@Service
class MemberService(
    private val memberRepository: MemberRepository,
    private val userRepository: UserRepository,
    private val accountAdministration: AccountAdministration,
    private val tagRefFinder: TagRefFinder,
    private val events: ApplicationEventPublisher,
) {
    @Transactional(readOnly = true)
    fun list(by: Actor, tenantId: TenantId): List<MemberResult> {
        by.requireCanManage(tenantId)
        val members = memberRepository.findAllByTenantId(tenantId)
        val users = userRepository.findAllByIds(members.map { it.userId }).associateBy { it.id }
        return members.mapNotNull { member -> users[member.userId]?.let { toResult(by, member, it) } }
    }

    @Transactional
    fun changeRole(command: ChangeMemberRoleCommand): MemberResult {
        val (member, user) = find(command.target)
        accountAdministration.changeRole(command.target.by, member, command.role)
        return toResult(command.target.by, memberRepository.save(member), user)
    }

    @Transactional
    fun replaceTags(command: ReplaceMemberTagsCommand): MemberResult {
        val (member, user) = find(command.target)
        command.target.by.requireCanManage(member.tenantId)
        member.replaceTags(tagRefFinder.findAll(command.tagIds))
        return toResult(command.target.by, memberRepository.save(member), user)
    }

    /** 비밀번호를 초기화하고 임시 비밀번호를 돌려준다. */
    @Transactional
    fun resetPassword(target: MemberTarget): String {
        val (_, user) = find(target)
        val temporaryPassword = accountAdministration.resetPassword(target.by, user)
        userRepository.save(user)
        return temporaryPassword
    }

    /** 구성원을 내보낸다. 계정과 함께 그 사람이 한 예약도 사라진다. */
    @Transactional
    fun delete(target: MemberTarget) {
        val (member, user) = find(target)
        accountAdministration.delete(target.by, user)
        events.publishEvent(MemberRemoved(member.id))
    }

    private fun find(target: MemberTarget): Pair<Member, User> {
        val member = memberRepository.findById(target.memberId)?.takeIf { it.tenantId == target.tenantId }
            ?: throw NotFoundException()
        val user = userRepository.findById(member.userId) ?: throw NotFoundException()
        return member to user
    }

    private fun toResult(by: Actor, member: Member, user: User) = MemberResult(
        id = member.id,
        loginId = user.loginId.value,
        name = user.name,
        email = user.email.value,
        role = member.role,
        tagIds = member.tagIds,
        locked = user.isLocked,
        self = user.id == by.userId,
    )
}
