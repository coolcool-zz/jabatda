package io.github.coolcool.jabatda.member.domain

import io.github.coolcool.jabatda.common.domain.DisplayName
import io.github.coolcool.jabatda.common.domain.UserId

enum class UserStatus {
    ACTIVE,

    /** 잠김. 비밀번호가 맞아도 로그인할 수 없고, 관리자의 비밀번호 초기화로만 풀린다. */
    LOCKED,
}

/**
 * 사용자 계정. 로그인하는 주체이며 어느 tenant에도 속하지 않는다.
 * tenant 소속과 그 안에서의 역할은 [Member]가 가진다.
 */
class User private constructor(
    systemAdmin: Boolean,
    loginId: LoginId,
    name: String,
    email: Email,
    password: PasswordHash,
    mustChangePassword: Boolean,
    id: UserId = UserId(0),
    status: UserStatus = UserStatus.ACTIVE,
    failedLoginCount: Int = 0,
) {
    val id: UserId = id

    /** 전체 관리자 여부. */
    val systemAdmin: Boolean = systemAdmin

    val loginId: LoginId = loginId

    var name: String = DisplayName.normalize(name, NAME_MAX_LENGTH, "이름")
        private set

    var email: Email = email
        private set

    /** 해시한 비밀번호. */
    var password: PasswordHash = password
        private set

    var status: UserStatus = status
        private set

    /** 연속으로 비밀번호를 틀린 횟수. */
    var failedLoginCount: Int = failedLoginCount
        private set

    /** 켜져 있으면 비밀번호를 바꾸기 전에는 다른 기능을 쓸 수 없다. */
    var mustChangePassword: Boolean = mustChangePassword
        private set

    /** 서버 기동 때 만들어지는 최초의 전체 관리자인가. 이 계정은 삭제할 수 없다. */
    val isInitialSystemAdmin: Boolean
        get() = loginId == INITIAL_SYSTEM_ADMIN_LOGIN_ID

    val isLocked: Boolean
        get() = status == UserStatus.LOCKED

    /**
     * 비밀번호가 맞는지 확인한다. 로그인, 본인 비밀번호 변경, 탈퇴 어디서든 이 메서드를 거친다.
     *
     * - 잠긴 계정은 비밀번호를 대조하지 않고 [PasswordCheckResult.LOCKED]를 돌려준다.
     * - 맞으면 틀린 횟수를 0으로 돌린다.
     * - 틀리면 횟수를 올리고, 연속 [MAX_FAILED_ATTEMPTS]번을 넘으면 계정을 잠근다.
     *
     * 틀린 횟수가 저장되어야 하므로 틀렸을 때 예외를 던지지 않고 결과로 알린다.
     * 호출한 쪽은 결과가 [PasswordCheckResult.LOCKED]이면 이 사용자의 `RefreshToken`을 모두 지워야 한다.
     */
    fun checkPassword(rawPassword: String, hasher: PasswordHasher): PasswordCheckResult {
        if (isLocked) {
            return PasswordCheckResult.LOCKED
        }
        if (hasher.matches(rawPassword, password)) {
            failedLoginCount = 0
            return PasswordCheckResult.MATCHED
        }
        failedLoginCount += 1
        if (failedLoginCount > MAX_FAILED_ATTEMPTS) {
            status = UserStatus.LOCKED
            return PasswordCheckResult.LOCKED
        }
        return PasswordCheckResult.MISMATCHED
    }

    /**
     * 본인이 비밀번호를 바꾼다. 현재 비밀번호가 맞아야 바뀐다.
     * 결과가 [PasswordCheckResult.MATCHED]일 때만 바뀐 것이다.
     * 새 비밀번호가 규칙에 맞지 않으면 예외를 던진다.
     */
    fun changePassword(currentPassword: String, newPassword: String, hasher: PasswordHasher): PasswordCheckResult {
        val result = checkPassword(currentPassword, hasher)
        if (result != PasswordCheckResult.MATCHED) {
            return result
        }
        password = hasher.hash(RawPassword.of(newPassword, loginId))
        mustChangePassword = false
        return result
    }

    /**
     * 관리자가 비밀번호를 임시 비밀번호로 초기화한다.
     * 잠금이 풀리고 틀린 횟수가 0이 되며, 다음 로그인 때 비밀번호를 바꿔야 한다.
     * 호출한 쪽은 이 사용자의 `RefreshToken`을 모두 지워야 한다.
     */
    fun resetPassword(temporaryPassword: String, hasher: PasswordHasher) {
        password = hasher.hash(RawPassword.of(temporaryPassword, loginId))
        status = UserStatus.ACTIVE
        failedLoginCount = 0
        mustChangePassword = true
    }

    /**
     * 서버 기동 때 최초 전체 관리자가 잠겨 있으면 주어진 비밀번호로 되살린다.
     * 잠겨 있지 않으면 아무것도 바꾸지 않고 `false`를 돌려준다.
     */
    fun recoverInitialSystemAdminIfLocked(rawPassword: String, hasher: PasswordHasher): Boolean {
        check(isInitialSystemAdmin) { "최초 전체 관리자 계정이 아니다." }
        if (!isLocked) {
            return false
        }
        password = hasher.hash(RawPassword.of(rawPassword, loginId))
        status = UserStatus.ACTIVE
        failedLoginCount = 0
        return true
    }

    /**
     * 삭제해도 되는 계정인지 계정 자신이 아는 범위에서 확인한다. 최초 전체 관리자는 삭제할 수 없다.
     * 마지막 tenant 관리자인지, 요청자에게 권한이 있는지는 [Member]를 함께 봐야 하므로 도메인 서비스가 판단한다.
     */
    fun requireDeletable() {
        if (isInitialSystemAdmin) {
            throw UserNotDeletableException("최초 전체 관리자 계정은 삭제할 수 없다.")
        }
    }

    override fun equals(other: Any?): Boolean =
        this === other || (other is User && id.value != 0L && id == other.id)

    override fun hashCode(): Int = User::class.hashCode()

    companion object {
        const val NAME_MAX_LENGTH = 50

        /** 연속으로 틀릴 수 있는 횟수. 이 횟수를 넘겨 틀리면 잠긴다. */
        const val MAX_FAILED_ATTEMPTS = 5

        val INITIAL_SYSTEM_ADMIN_LOGIN_ID = LoginId("jabatda_admin")
        const val INITIAL_SYSTEM_ADMIN_NAME = "전체 관리자"

        /** 메일을 받지 않는 주소다. `.invalid`는 실제 도메인이 될 수 없게 예약된 이름이라 다른 사람의 주소와 겹치지 않는다. */
        val INITIAL_SYSTEM_ADMIN_EMAIL = Email("jabatda_admin@jabatda.invalid")

        /** 초대를 수락해 가입하는 사용자. 비밀번호를 본인이 정한다. */
        fun signUp(loginId: LoginId, name: String, email: Email, rawPassword: String, hasher: PasswordHasher): User =
            User(
                systemAdmin = false,
                loginId = loginId,
                name = name,
                email = email,
                password = hasher.hash(RawPassword.of(rawPassword, loginId)),
                mustChangePassword = false,
            )

        /**
         * 관리자가 대신 만드는 사용자. 전체 관리자가 tenant를 직접 만들 때의 첫 tenant 관리자와,
         * 전체 관리자가 추가로 만드는 전체 관리자가 해당한다. 첫 로그인 때 비밀번호를 바꿔야 한다.
         */
        fun createWithTemporaryPassword(
            loginId: LoginId,
            name: String,
            email: Email,
            temporaryPassword: String,
            hasher: PasswordHasher,
            systemAdmin: Boolean,
        ): User =
            User(
                systemAdmin = systemAdmin,
                loginId = loginId,
                name = name,
                email = email,
                password = hasher.hash(RawPassword.of(temporaryPassword, loginId)),
                mustChangePassword = true,
            )

        /**
         * 서버 기동 때 만드는 최초의 전체 관리자. 로그인 ID, 이름, 이메일은 고정이고 비밀번호만 받는다.
         * 이름과 이메일은 사람이 입력할 길이 없어 뜻 없는 고정값을 쓴다.
         */
        fun initialSystemAdmin(rawPassword: String, hasher: PasswordHasher): User =
            User(
                systemAdmin = true,
                loginId = INITIAL_SYSTEM_ADMIN_LOGIN_ID,
                name = INITIAL_SYSTEM_ADMIN_NAME,
                email = INITIAL_SYSTEM_ADMIN_EMAIL,
                password = hasher.hash(RawPassword.of(rawPassword, INITIAL_SYSTEM_ADMIN_LOGIN_ID)),
                mustChangePassword = false,
            )

        /**
         * 저장되어 있던 값으로 되살린다. 리포지토리 구현만 쓴다.
         * 새로 만드는 것이 아니므로 권한이나 유일성 같은 생성 규칙은 다시 검사하지 않는다.
         */
        fun restore(
            id: UserId,
            systemAdmin: Boolean,
            loginId: LoginId,
            name: String,
            email: Email,
            password: PasswordHash,
            status: UserStatus,
            failedLoginCount: Int,
            mustChangePassword: Boolean,
        ): User = User(systemAdmin, loginId, name, email, password, mustChangePassword, id, status, failedLoginCount)
    }
}
