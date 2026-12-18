package io.github.coolcool.jabatda.member.application

import io.github.coolcool.jabatda.common.application.NotFoundException
import io.github.coolcool.jabatda.common.application.TenantDirectory
import io.github.coolcool.jabatda.common.domain.InvalidValueException
import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.member.domain.AccountRegistrar
import io.github.coolcool.jabatda.member.domain.Email
import io.github.coolcool.jabatda.member.domain.Invitation
import io.github.coolcool.jabatda.member.domain.InvitationAvailability
import io.github.coolcool.jabatda.member.domain.InvitationKind
import io.github.coolcool.jabatda.member.domain.InvitationRepository
import io.github.coolcool.jabatda.member.domain.InvitationToken
import io.github.coolcool.jabatda.member.domain.LoginId
import io.github.coolcool.jabatda.member.domain.NewAccount
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.ZoneId

/** 초대 링크를 열었을 때 보여 주는 값. [tenantName]은 구성원 초대에만 있다. */
data class InvitationPreview(val kind: InvitationKind, val tenantName: String?)

/** 새로 만들 tenant. tenant 생성 초대를 수락할 때만 받는다. */
data class NewTenant(val id: TenantId, val name: String, val timezone: ZoneId)

data class AcceptInvitationCommand(
    val code: String,
    val loginId: String,
    val name: String,
    val email: String,
    val password: String,
    val newTenant: NewTenant?,
)

/** 초대 링크로 가입하기. */
@Service
class SignupService(
    private val invitationRepository: InvitationRepository,
    private val accountRegistrar: AccountRegistrar,
    private val tenantDirectory: TenantDirectory,
    private val clock: Clock,
) {
    /** 쓸 수 있는 초대만 알려 준다. 없는 코드, 만료, 폐기, 사용됨을 구분하지 않고 없다고 답한다. */
    @Transactional(readOnly = true)
    fun preview(code: String): InvitationPreview {
        val invitation = token(code)?.let(invitationRepository::findByToken) ?: throw NotFoundException()
        if (invitation.availability(clock.instant()) != InvitationAvailability.USABLE) {
            throw NotFoundException()
        }
        val tenantName = invitation.tenantId?.let { tenantDirectory.find(it)?.name ?: throw NotFoundException() }
        return InvitationPreview(invitation.kind, tenantName)
    }

    /**
     * 초대를 수락해 가입한다. 초대를 잠그고 읽어서, tenant 생성 초대가 동시에 두 번 수락되지 않게 한다.
     * 초대의 종류에 맞는 가입 방식은 초대에 적혀 있으므로 [AcceptInvitationCommand.newTenant]가 있는지로 정하지 않는다.
     */
    @Transactional
    fun accept(command: AcceptInvitationCommand) {
        val invitation = token(command.code)?.let(invitationRepository::findByTokenForUpdate)
            ?: throw NotFoundException()
        val account = NewAccount(LoginId(command.loginId), command.name, Email(command.email))
        val now = clock.instant()
        when (invitation.kind) {
            InvitationKind.MEMBER ->
                accountRegistrar.acceptMemberInvitation(invitation, account, command.password, now)
            InvitationKind.TENANT_CREATION -> acceptTenantCreation(invitation, account, command)
        }
        invitationRepository.save(invitation)
    }

    private fun acceptTenantCreation(invitation: Invitation, account: NewAccount, command: AcceptInvitationCommand) {
        val newTenant = command.newTenant ?: throw InvalidValueException("새 tenant의 ID, 이름, 시간대가 필요하다.")
        accountRegistrar.acceptTenantCreationInvitation(
            invitation, account, command.password, newTenant.id, newTenant.name, newTenant.timezone, clock.instant(),
        )
    }

    private fun token(code: String): InvitationToken? =
        try {
            InvitationToken(code)
        } catch (e: InvalidValueException) {
            // 형식이 틀린 코드로 만들어진 초대는 없다.
            null
        }
}
