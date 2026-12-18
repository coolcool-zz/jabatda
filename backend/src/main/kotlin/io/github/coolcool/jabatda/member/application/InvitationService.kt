package io.github.coolcool.jabatda.member.application

import io.github.coolcool.jabatda.common.application.NotFoundException
import io.github.coolcool.jabatda.common.domain.Actor
import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.member.domain.Invitation
import io.github.coolcool.jabatda.member.domain.InvitationAvailability
import io.github.coolcool.jabatda.member.domain.InvitationRepository
import io.github.coolcool.jabatda.member.domain.InvitationToken
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Duration
import java.time.Instant

/** 초대 링크 한 건. [code]를 링크에 넣는다. */
data class InvitationResult(val code: String, val expiresAt: Instant?, val availability: InvitationAvailability)

/** [tenantId]가 있으면 그 tenant의 구성원 초대를, `null`이면 tenant 생성 초대를 다룬다. */
data class ListInvitationsQuery(val by: Actor, val tenantId: TenantId?)

/** [expiresInDays]가 `null`이면 만료되지 않는 초대다. */
data class CreateInvitationCommand(val by: Actor, val tenantId: TenantId?, val expiresInDays: Int?)

data class RevokeInvitationCommand(val by: Actor, val tenantId: TenantId?, val code: String)

/** 초대 링크 만들기, 목록, 폐기. 구성원 초대와 tenant 생성 초대를 함께 맡는다. */
@Service
class InvitationService(
    private val invitationRepository: InvitationRepository,
    private val secretTokens: SecretTokens,
    private val clock: Clock,
) {
    @Transactional(readOnly = true)
    fun list(query: ListInvitationsQuery): List<InvitationResult> {
        requireCanManageInvitations(query.by, query.tenantId)
        val now = clock.instant()
        return invitationRepository.findAllByTenantId(query.tenantId).map { it.toResult(now) }
    }

    @Transactional
    fun create(command: CreateInvitationCommand): InvitationResult {
        val now = clock.instant()
        val expiresAt = command.expiresInDays?.let { now.plus(Duration.ofDays(it.toLong())) }
        val token = InvitationToken(secretTokens.newInvitationCode())
        val invitation =
            if (command.tenantId != null) Invitation.forMember(command.by, command.tenantId, token, expiresAt, now)
            else Invitation.forTenantCreation(command.by, token, expiresAt, now)
        return invitationRepository.save(invitation).toResult(now)
    }

    @Transactional
    fun revoke(command: RevokeInvitationCommand): InvitationResult {
        val invitation = invitationRepository.findByToken(InvitationToken(command.code))
            ?.takeIf { it.tenantId == command.tenantId }
            ?: throw NotFoundException()
        invitation.revoke(command.by)
        return invitationRepository.save(invitation).toResult(clock.instant())
    }

    private fun requireCanManageInvitations(by: Actor, tenantId: TenantId?) {
        if (tenantId != null) by.requireCanManage(tenantId) else by.requireSystemAdmin()
    }

    private fun Invitation.toResult(now: Instant) = InvitationResult(token.value, expiresAt, availability(now))
}
