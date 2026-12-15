package io.github.coolcool.jabatda.member.domain

import io.github.coolcool.jabatda.common.domain.Actor
import io.github.coolcool.jabatda.common.domain.MemberRole
import io.github.coolcool.jabatda.common.domain.TenantId
import java.time.Instant
import java.time.ZoneId

/** 새 계정에 입력받는 값. */
data class NewAccount(
    val loginId: LoginId,
    val name: String,
    val email: Email,
)

/**
 * 관리자가 대신 만든 계정.
 * [temporaryPassword]는 만든 관리자에게 한 번만 보여 주는 값이며 저장하지 않는다.
 * [member]는 tenant에 속하지 않는 전체 관리자 계정이면 `null`이다.
 */
class ProvisionedAccount(
    val user: User,
    val member: Member?,
    val temporaryPassword: String,
)

/**
 * 계정을 만든다. 계정이 만들어지는 네 가지 길을 모두 맡는다.
 *
 * `User`, `Member`, `Tenant`, `Invitation`을 함께 다루므로 도메인 서비스다.
 * 새로 만든 `User`와 `Member`는 여기서 저장한다. 넘겨받은 `Invitation`의 저장은 호출한 쪽이 한다.
 * 하나라도 실패하면 아무것도 만들어지지 않아야 하므로 한 트랜잭션 안에서 불러야 한다.
 *
 * 로그인 ID, 이메일, tenant ID의 유일성과 tenant 생성 초대의 1회 사용은 사전 조회만으로는
 * 동시 요청에서 보장되지 않는다. DB 제약이나 락으로 따로 보장해야 한다.
 */
class AccountRegistrar(
    private val userRepository: UserRepository,
    private val memberRepository: MemberRepository,
    private val tenantCreator: TenantCreator,
    private val passwordHasher: PasswordHasher,
    private val temporaryPasswordGenerator: TemporaryPasswordGenerator,
) {
    /** 구성원 초대를 수락해 가입한다. 초대에 적힌 tenant의 일반 사용자가 된다. */
    fun acceptMemberInvitation(invitation: Invitation, account: NewAccount, rawPassword: String, now: Instant): Member {
        invitation.requireAcceptable(InvitationKind.MEMBER, now)
        val tenantId = invitation.tenantId ?: throw InvitationKindMismatchException()
        requireUnused(account)

        val user = userRepository.save(
            User.signUp(account.loginId, account.name, account.email, rawPassword, passwordHasher),
        )
        val member = memberRepository.save(Member(tenantId, user.id, MemberRole.MEMBER))
        invitation.accept(now)
        return member
    }

    /** tenant 생성 초대를 수락해 가입한다. 새 tenant가 만들어지고 가입한 사람이 그 tenant의 관리자가 된다. */
    fun acceptTenantCreationInvitation(
        invitation: Invitation,
        account: NewAccount,
        rawPassword: String,
        tenantId: TenantId,
        tenantName: String,
        timezone: ZoneId,
        now: Instant,
    ): Member {
        invitation.requireAcceptable(InvitationKind.TENANT_CREATION, now)
        requireUnused(account)

        // 비밀번호 규칙 위반으로 실패할 수 있으므로 tenant를 만들기 전에 User를 먼저 만든다.
        val newUser = User.signUp(account.loginId, account.name, account.email, rawPassword, passwordHasher)
        tenantCreator.create(tenantId, tenantName, timezone)
        val user = userRepository.save(newUser)
        val member = memberRepository.save(Member(tenantId, user.id, MemberRole.ADMIN))
        invitation.accept(now)
        return member
    }

    /**
     * 전체 관리자가 tenant를 직접 만든다. tenant와 그 첫 관리자 계정이 함께 만들어진다.
     * 첫 관리자의 비밀번호는 임시 비밀번호이고 첫 로그인 때 바꿔야 한다.
     */
    fun createTenantWithAdmin(
        by: Actor,
        tenantId: TenantId,
        tenantName: String,
        timezone: ZoneId,
        admin: NewAccount,
    ): ProvisionedAccount {
        by.requireSystemAdmin()
        requireUnused(admin)

        val temporaryPassword = temporaryPasswordGenerator.generate()
        val newUser = User.createWithTemporaryPassword(
            admin.loginId, admin.name, admin.email, temporaryPassword, passwordHasher, systemAdmin = false,
        )
        tenantCreator.create(tenantId, tenantName, timezone)
        val user = userRepository.save(newUser)
        val member = memberRepository.save(Member(tenantId, user.id, MemberRole.ADMIN))
        return ProvisionedAccount(user, member, temporaryPassword)
    }

    /** 전체 관리자가 다른 전체 관리자 계정을 만든다. 비밀번호는 임시 비밀번호이고 첫 로그인 때 바꿔야 한다. */
    fun createSystemAdmin(by: Actor, account: NewAccount): ProvisionedAccount {
        by.requireSystemAdmin()
        requireUnused(account)

        val temporaryPassword = temporaryPasswordGenerator.generate()
        val user = userRepository.save(
            User.createWithTemporaryPassword(
                account.loginId, account.name, account.email, temporaryPassword, passwordHasher, systemAdmin = true,
            ),
        )
        return ProvisionedAccount(user, null, temporaryPassword)
    }

    private fun requireUnused(account: NewAccount) {
        if (userRepository.existsByLoginId(account.loginId)) {
            throw LoginIdAlreadyUsedException()
        }
        if (userRepository.existsByEmail(account.email)) {
            throw EmailAlreadyUsedException()
        }
    }
}
