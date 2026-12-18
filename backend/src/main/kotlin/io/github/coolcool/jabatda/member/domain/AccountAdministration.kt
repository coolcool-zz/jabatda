package io.github.coolcool.jabatda.member.domain

import io.github.coolcool.jabatda.common.domain.Actor
import io.github.coolcool.jabatda.common.domain.MemberRole
import io.github.coolcool.jabatda.common.domain.PermissionDeniedException

/**
 * 이미 있는 계정을 관리한다. 역할 변경, 비밀번호 초기화, 계정 삭제, 탈퇴를 맡는다.
 *
 * 요청자의 권한, 대상의 소속, 같은 tenant의 다른 관리자를 함께 봐야 하므로 도메인 서비스다.
 * 넘겨받은 `User`와 `Member`의 변경 저장은 호출한 쪽이 한다. 삭제는 여기서 한다.
 *
 * "tenant에 관리자가 한 명 이상 남아야 한다"는 규칙은 사전 조회만으로는 동시 요청에서 보장되지 않는다.
 * 락으로 따로 보장해야 한다.
 */
class AccountAdministration(
    private val userRepository: UserRepository,
    private val memberRepository: MemberRepository,
    private val refreshTokenRepository: RefreshTokenRepository,
    private val passwordService: PasswordService,
    private val passwordHasher: PasswordHasher,
    private val temporaryPasswordGenerator: TemporaryPasswordGenerator,
) {
    /** 구성원의 역할을 바꾼다. 그 tenant를 관리할 수 있어야 하고, 마지막 관리자의 역할은 바꿀 수 없다. */
    fun changeRole(by: Actor, member: Member, role: MemberRole) {
        by.requireCanManage(member.tenantId)
        if (member.role == role) {
            return
        }
        if (member.isAdmin) {
            requireNotLastAdmin(member)
        }
        member.changeRole(role)
    }

    /**
     * 비밀번호를 임시 비밀번호로 초기화하고 그 값을 돌려준다. 값은 관리자에게 한 번만 보여 준다.
     * 전체 관리자는 모든 사용자를, tenant 관리자는 자기 tenant의 구성원을 초기화할 수 있다.
     * 전체 관리자 계정은 다른 전체 관리자만 초기화할 수 있다. 자기 비밀번호는 비밀번호 변경으로 바꾼다.
     * 그 사용자의 갱신 토큰을 모두 지운다.
     */
    fun resetPassword(by: Actor, target: User): String {
        if (target.systemAdmin && by.userId == target.id) {
            throw PermissionDeniedException("전체 관리자는 자기 비밀번호를 초기화할 수 없다.")
        }
        requireCanAdminister(by, target)
        val temporaryPassword = temporaryPasswordGenerator.generate()
        target.resetPassword(temporaryPassword, passwordHasher)
        refreshTokenRepository.deleteAllByUserId(target.id)
        return temporaryPassword
    }

    /**
     * 관리자가 다른 사람의 계정을 삭제한다. `Member`와 `RefreshToken`도 함께 삭제한다.
     *
     * - 전체 관리자는 최초 전체 관리자를 뺀 모든 계정을, tenant 관리자는 자기 tenant의 구성원을 삭제할 수 있다.
     * - 자기 계정은 삭제할 수 없다.
     * - tenant의 마지막 관리자는 삭제할 수 없다.
     *
     * 그 구성원이 한 `Reservation`의 삭제는 `reservation` 컨텍스트의 일이라 여기서 하지 않는다.
     */
    fun delete(by: Actor, target: User) {
        target.requireDeletable()
        if (by.userId == target.id) {
            throw PermissionDeniedException("자기 계정은 스스로 삭제할 수 없다.")
        }
        val member = requireCanAdminister(by, target)
        if (member != null && member.isAdmin) {
            requireNotLastAdmin(member)
        }
        remove(target, member)
    }

    /**
     * 탈퇴한다. 일반 사용자 본인만 할 수 있고, 비밀번호가 맞아야 삭제된다.
     * 결과가 `MATCHED`일 때만 삭제된 것이다. 틀린 것은 로그인 실패와 같은 횟수에 들어간다.
     */
    fun withdraw(by: Actor, user: User, rawPassword: String): PasswordCheckResult {
        val isOrdinaryMemberSelf = by is Actor.TenantMember && by.role == MemberRole.MEMBER && by.userId == user.id
        if (!isOrdinaryMemberSelf) {
            throw PermissionDeniedException("탈퇴는 일반 사용자 본인만 할 수 있다.")
        }
        val result = passwordService.verify(user, rawPassword)
        if (result == PasswordCheckResult.MATCHED) {
            remove(user, memberRepository.findByUserId(user.id))
        }
        return result
    }

    /** [by]가 [target]의 계정을 관리할 수 있는지 확인하고, [target]의 구성원 정보를 돌려준다. */
    private fun requireCanAdminister(by: Actor, target: User): Member? {
        val member = memberRepository.findByUserId(target.id)
        val allowed = when (by) {
            is Actor.SystemAdmin -> true
            is Actor.TenantMember -> member != null && by.canManage(member.tenantId)
        }
        if (!allowed) {
            throw PermissionDeniedException("이 계정을 관리할 권한이 없다.")
        }
        return member
    }

    private fun requireNotLastAdmin(admin: Member) {
        if (memberRepository.countByTenantIdAndRole(admin.tenantId, MemberRole.ADMIN) <= 1) {
            throw LastAdminException()
        }
    }

    private fun remove(user: User, member: Member?) {
        refreshTokenRepository.deleteAllByUserId(user.id)
        if (member != null) {
            memberRepository.delete(member)
        }
        userRepository.delete(user)
    }
}
