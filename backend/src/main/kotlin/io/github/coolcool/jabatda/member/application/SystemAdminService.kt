package io.github.coolcool.jabatda.member.application

import io.github.coolcool.jabatda.common.application.NotFoundException
import io.github.coolcool.jabatda.common.domain.Actor
import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.common.domain.UserId
import io.github.coolcool.jabatda.member.domain.AccountAdministration
import io.github.coolcool.jabatda.member.domain.AccountRegistrar
import io.github.coolcool.jabatda.member.domain.Email
import io.github.coolcool.jabatda.member.domain.LoginId
import io.github.coolcool.jabatda.member.domain.NewAccount
import io.github.coolcool.jabatda.member.domain.User
import io.github.coolcool.jabatda.member.domain.UserRepository
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.ZoneId

/** 전체 관리자 계정 하나. [initial]은 서버가 처음 만든 계정인가, [self]는 요청자 자신인가다. */
data class SystemAdminResult(
    val userId: UserId,
    val loginId: String,
    val name: String,
    val email: String,
    val locked: Boolean,
    val self: Boolean,
    val initial: Boolean,
)

data class NewAccountCommand(val loginId: String, val name: String, val email: String) {
    fun toNewAccount() = NewAccount(LoginId(loginId), name, Email(email))
}

data class CreateSystemAdminCommand(val by: Actor, val account: NewAccountCommand)

data class CreateTenantCommand(
    val by: Actor,
    val tenantId: TenantId,
    val tenantName: String,
    val timezone: ZoneId,
    val admin: NewAccountCommand,
)

data class SystemAdminTarget(val by: Actor, val userId: UserId)

/** 전체 관리자만 하는 일 가운데 계정을 만들고 지우는 것. */
@Service
class SystemAdminService(
    private val userRepository: UserRepository,
    private val accountRegistrar: AccountRegistrar,
    private val accountAdministration: AccountAdministration,
) {
    @Transactional(readOnly = true)
    fun list(by: Actor): List<SystemAdminResult> {
        by.requireSystemAdmin()
        return userRepository.findAllSystemAdmins().map {
            SystemAdminResult(
                userId = it.id,
                loginId = it.loginId.value,
                name = it.name,
                email = it.email.value,
                locked = it.isLocked,
                self = it.id == by.userId,
                initial = it.isInitialSystemAdmin,
            )
        }
    }

    /** 전체 관리자 계정을 만들고 임시 비밀번호를 돌려준다. */
    @Transactional
    fun create(command: CreateSystemAdminCommand): String =
        accountRegistrar.createSystemAdmin(command.by, command.account.toNewAccount()).temporaryPassword

    /** tenant와 그 첫 관리자 계정을 함께 만들고, 첫 관리자의 임시 비밀번호를 돌려준다. */
    @Transactional
    fun createTenant(command: CreateTenantCommand): String =
        accountRegistrar.createTenantWithAdmin(
            command.by, command.tenantId, command.tenantName, command.timezone, command.admin.toNewAccount(),
        ).temporaryPassword

    @Transactional
    fun resetPassword(target: SystemAdminTarget): String {
        val admin = find(target)
        val temporaryPassword = accountAdministration.resetPassword(target.by, admin)
        userRepository.save(admin)
        return temporaryPassword
    }

    @Transactional
    fun delete(target: SystemAdminTarget) {
        accountAdministration.delete(target.by, find(target))
    }

    /** 전체 관리자가 아닌 사용자는 여기서 다루는 대상이 아니므로 없다고 답한다. */
    private fun find(target: SystemAdminTarget): User {
        target.by.requireSystemAdmin()
        return userRepository.findById(target.userId)?.takeIf { it.systemAdmin } ?: throw NotFoundException()
    }
}

/** 서버 기동 때 최초 전체 관리자 계정을 준비한다. */
@Service
class InitialAdminService(
    private val userRepository: UserRepository,
    private val passwordHasher: io.github.coolcool.jabatda.member.domain.PasswordHasher,
    private val authProperties: AuthProperties,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    /**
     * 계정이 없으면 설정된 비밀번호로 만든다. 있는데 잠겨 있으면 설정된 비밀번호로 되살린다.
     * 잠기지 않은 계정의 비밀번호는 건드리지 않는다. 사람이 바꾼 비밀번호를 재기동이 되돌리면 안 되기 때문이다.
     */
    @Transactional
    fun prepare() {
        val password = authProperties.initialAdminPassword
        val existing = userRepository.findByLoginId(User.INITIAL_SYSTEM_ADMIN_LOGIN_ID)
        if (existing == null) {
            userRepository.save(User.initialSystemAdmin(password, passwordHasher))
            log.info("최초 전체 관리자 계정({})을 만들었습니다.", User.INITIAL_SYSTEM_ADMIN_LOGIN_ID)
        } else if (existing.recoverInitialSystemAdminIfLocked(password, passwordHasher)) {
            userRepository.save(existing)
            log.info("잠겨 있던 최초 전체 관리자 계정을 되살렸습니다.")
        }
    }
}
