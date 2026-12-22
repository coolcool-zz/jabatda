package io.github.coolcool.jabatda.member.domain

/**
 * 비밀번호를 확인하고 바꾼다. 비밀번호를 바꾸면 `RefreshToken`을 함께 지워야 하므로 도메인 서비스다.
 *
 * 비밀번호가 틀려도 예외를 던지지 않고 결과(`false`)로 알린다. 어떤 거절로 답할지는 호출한 쪽이 정한다.
 * 넘겨받은 `User`의 저장은 호출한 쪽이 한다.
 */
class PasswordService(
    private val refreshTokenRepository: RefreshTokenRepository,
    private val passwordHasher: PasswordHasher,
) {
    /** 비밀번호가 맞는지 확인한다. 로그인과 탈퇴처럼 본인 확인이 필요한 곳에서 쓴다. */
    fun verify(user: User, rawPassword: String): Boolean = user.checkPassword(rawPassword, passwordHasher)

    /**
     * 본인이 비밀번호를 바꾼다. 바뀌었으면 `true`, 현재 비밀번호가 틀려 바뀌지 않았으면 `false`다.
     * 바뀌면 [currentSession](이 요청을 보낸 로그인의 갱신 토큰)만 남기고 나머지 갱신 토큰을 지운다.
     * [currentSession]이 `null`이면 모두 지운다.
     */
    fun change(
        user: User,
        currentPassword: String,
        newPassword: String,
        currentSession: RefreshToken?,
    ): Boolean {
        if (!user.changePassword(currentPassword, newPassword, passwordHasher)) {
            return false
        }
        if (currentSession != null && currentSession.userId == user.id) {
            refreshTokenRepository.deleteAllByUserIdExcept(user.id, currentSession)
        } else {
            refreshTokenRepository.deleteAllByUserId(user.id)
        }
        return true
    }
}
