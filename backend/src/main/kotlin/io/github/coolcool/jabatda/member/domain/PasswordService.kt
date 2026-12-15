package io.github.coolcool.jabatda.member.domain

/**
 * 비밀번호를 확인하고 바꾼다. 비밀번호 확인 결과에 따라 `RefreshToken`을 함께 지워야 하므로 도메인 서비스다.
 *
 * 비밀번호가 틀려도 예외를 던지지 않고 결과로 알린다. 틀린 횟수와 잠금이 저장되어야 하기 때문이다.
 * 넘겨받은 `User`의 저장은 호출한 쪽이 하며, 결과가 `MATCHED`가 아니어도 저장해야 한다.
 */
class PasswordService(
    private val refreshTokenRepository: RefreshTokenRepository,
    private val passwordHasher: PasswordHasher,
) {
    /**
     * 비밀번호가 맞는지 확인한다. 로그인과 탈퇴처럼 본인 확인이 필요한 곳에서 쓴다.
     * 계정이 잠겨 있거나 이번에 잠기면 그 사용자의 갱신 토큰을 모두 지운다.
     */
    fun verify(user: User, rawPassword: String): PasswordCheckResult {
        val result = user.checkPassword(rawPassword, passwordHasher)
        if (result == PasswordCheckResult.LOCKED) {
            refreshTokenRepository.deleteAllByUserId(user.id)
        }
        return result
    }

    /**
     * 본인이 비밀번호를 바꾼다. 결과가 `MATCHED`일 때만 바뀐 것이다.
     * 바뀌면 [currentSession](이 요청을 보낸 로그인의 갱신 토큰)만 남기고 나머지 갱신 토큰을 지운다.
     * [currentSession]이 `null`이면 모두 지운다.
     */
    fun change(
        user: User,
        currentPassword: String,
        newPassword: String,
        currentSession: RefreshToken?,
    ): PasswordCheckResult {
        val result = user.changePassword(currentPassword, newPassword, passwordHasher)
        when (result) {
            PasswordCheckResult.MATCHED ->
                if (currentSession != null && currentSession.userId == user.id) {
                    refreshTokenRepository.deleteAllByUserIdExcept(user.id, currentSession)
                } else {
                    refreshTokenRepository.deleteAllByUserId(user.id)
                }
            PasswordCheckResult.LOCKED -> refreshTokenRepository.deleteAllByUserId(user.id)
            PasswordCheckResult.MISMATCHED -> Unit
        }
        return result
    }
}
