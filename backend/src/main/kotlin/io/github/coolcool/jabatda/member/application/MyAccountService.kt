package io.github.coolcool.jabatda.member.application

import io.github.coolcool.jabatda.common.application.Caller
import io.github.coolcool.jabatda.common.application.CallerLoader
import io.github.coolcool.jabatda.common.application.Membership
import io.github.coolcool.jabatda.common.application.UnauthenticatedException
import io.github.coolcool.jabatda.common.domain.Actor
import io.github.coolcool.jabatda.common.domain.MemberRemoved
import io.github.coolcool.jabatda.common.domain.UserId
import io.github.coolcool.jabatda.member.domain.AccountAdministration
import io.github.coolcool.jabatda.member.domain.MemberRepository
import io.github.coolcool.jabatda.member.domain.PasswordService
import io.github.coolcool.jabatda.member.domain.RefreshTokenRepository
import io.github.coolcool.jabatda.member.domain.UserRepository
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

data class ChangePasswordCommand(
    val userId: UserId,
    val currentPassword: String,
    val newPassword: String,
    /** 이 요청을 보낸 로그인의 갱신 토큰 원문. 이 로그인만 남기고 나머지를 끊는 데 쓴다. */
    val rawRefreshToken: String?,
)

data class WithdrawCommand(val by: Actor, val password: String)

/** 로그인한 사람이 자기 계정에 하는 일. */
@Service
class MyAccountService(
    private val userRepository: UserRepository,
    private val memberRepository: MemberRepository,
    private val refreshTokenRepository: RefreshTokenRepository,
    private val passwordService: PasswordService,
    private val accountAdministration: AccountAdministration,
    private val secretTokens: SecretTokens,
    private val events: ApplicationEventPublisher,
) : CallerLoader {
    @Transactional(readOnly = true)
    override fun load(userId: UserId): Caller? {
        val user = userRepository.findById(userId) ?: return null
        val member = memberRepository.findByUserId(userId)
        if (member == null && !user.systemAdmin) {
            return null
        }
        return Caller(
            userId = user.id,
            loginId = user.loginId.value,
            name = user.name,
            email = user.email.value,
            systemAdmin = user.systemAdmin,
            mustChangePassword = user.mustChangePassword,
            membership = member?.let { Membership(it.tenantId, it.id, it.role) },
        )
    }

    @Transactional
    fun changePassword(command: ChangePasswordCommand) {
        val user = userRepository.findById(command.userId) ?: throw UnauthenticatedException()
        val currentSession = command.rawRefreshToken
            ?.takeIf { it.isNotBlank() }
            ?.let { refreshTokenRepository.findByToken(secretTokens.hash(it)) }
        if (!passwordService.change(user, command.currentPassword, command.newPassword, currentSession)) {
            throw InvalidCredentialsException(InvalidCredentialsException.Reason.CURRENT_PASSWORD)
        }
        userRepository.save(user)
    }

    /** 탈퇴한다. 계정과 함께 그 사람이 한 예약도 사라진다. */
    @Transactional
    fun withdraw(command: WithdrawCommand) {
        val user = userRepository.findById(command.by.userId) ?: throw UnauthenticatedException()
        val member = memberRepository.findByUserId(user.id)
        if (!accountAdministration.withdraw(command.by, user, command.password)) {
            throw InvalidCredentialsException(InvalidCredentialsException.Reason.PASSWORD)
        }
        member?.let { events.publishEvent(MemberRemoved(it.id)) }
    }
}
