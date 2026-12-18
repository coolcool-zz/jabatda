package io.github.coolcool.jabatda.member.presentation

import io.github.coolcool.jabatda.common.application.Caller
import io.github.coolcool.jabatda.common.application.TenantDirectory
import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.common.presentation.AllowPasswordChangePending
import io.github.coolcool.jabatda.common.presentation.timezoneOf
import io.github.coolcool.jabatda.member.application.AcceptInvitationCommand
import io.github.coolcool.jabatda.member.application.AuthProperties
import io.github.coolcool.jabatda.member.application.AuthService
import io.github.coolcool.jabatda.member.application.ChangePasswordCommand
import io.github.coolcool.jabatda.member.application.IssuedTokens
import io.github.coolcool.jabatda.member.application.LoginCommand
import io.github.coolcool.jabatda.member.application.MyAccountService
import io.github.coolcool.jabatda.member.application.NewTenant
import io.github.coolcool.jabatda.member.application.SignupService
import io.github.coolcool.jabatda.member.application.WithdrawCommand
import jakarta.validation.Valid
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseCookie
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.CookieValue
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.time.Duration

/**
 * 갱신 토큰을 담는 쿠키. 스크립트가 읽을 수 없고(`HttpOnly`), 다른 사이트에서 온 요청에는 붙지 않는다(`SameSite=Strict`).
 * 경로를 `/api`로 둔 이유: 토큰 갱신과 로그아웃뿐 아니라 비밀번호 변경도 이 쿠키를 봐야 한다.
 * 비밀번호를 바꾸면 지금 이 로그인만 남기고 나머지를 끊는데, 어느 것이 "지금 이 로그인"인지를 이 쿠키로 안다.
 */
internal const val REFRESH_COOKIE = "jabatda_refresh"

/** 로그인, 토큰 갱신, 로그아웃. 로그인하지 않아도 부를 수 있다. */
@RestController
class AuthController(
    private val authService: AuthService,
    private val authProperties: AuthProperties,
) {
    @PostMapping("/api/auth/login")
    fun login(@RequestBody request: LoginRequest): ResponseEntity<AccessTokenResponse> =
        respond(authService.login(LoginCommand(request.loginId, request.password)))

    /** 쿠키의 갱신 토큰으로 새 접근 토큰을 받는다. 갱신 토큰도 새것으로 바뀐다. */
    @PostMapping("/api/auth/refresh")
    fun refresh(@CookieValue(REFRESH_COOKIE, required = false) refreshToken: String?): ResponseEntity<AccessTokenResponse> =
        respond(authService.refresh(refreshToken))

    @PostMapping("/api/auth/logout")
    fun logout(@CookieValue(REFRESH_COOKIE, required = false) refreshToken: String?): ResponseEntity<Void> {
        authService.logout(refreshToken)
        return ResponseEntity.noContent()
            .header(HttpHeaders.SET_COOKIE, refreshCookie("", Duration.ZERO).toString())
            .build()
    }

    private fun respond(tokens: IssuedTokens): ResponseEntity<AccessTokenResponse> =
        ResponseEntity.ok()
            .header(
                HttpHeaders.SET_COOKIE,
                refreshCookie(tokens.refreshToken, authProperties.refreshTokenValidity).toString(),
            )
            .body(AccessTokenResponse(tokens.accessToken))

    private fun refreshCookie(value: String, maxAge: Duration): ResponseCookie =
        ResponseCookie.from(REFRESH_COOKIE, value)
            .httpOnly(true)
            .secure(authProperties.cookieSecure)
            .sameSite("Strict")
            .path("/api")
            .maxAge(maxAge)
            .build()
}

/** 로그인한 사람이 자기 계정에 하는 일. */
@RestController
class MeController(
    private val myAccountService: MyAccountService,
    private val tenantDirectory: TenantDirectory,
) {
    @GetMapping("/api/me")
    fun me(@AllowPasswordChangePending caller: Caller): MeResponse =
        MeResponse.from(caller, caller.membership?.takeUnless { caller.systemAdmin }?.let { tenantDirectory.find(it.tenantId) })

    @PostMapping("/api/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun changePassword(
        @AllowPasswordChangePending caller: Caller,
        @CookieValue(REFRESH_COOKIE, required = false) refreshToken: String?,
        @Valid @RequestBody request: ChangePasswordRequest,
    ) {
        myAccountService.changePassword(
            ChangePasswordCommand(caller.userId, request.currentPassword, request.newPassword, refreshToken),
        )
    }

    @PostMapping("/api/me/withdrawal")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun withdraw(caller: Caller, @RequestBody request: WithdrawRequest) {
        myAccountService.withdraw(WithdrawCommand(caller.actor, request.password))
    }
}

/** 초대 링크로 가입하기. 로그인하지 않아도 부를 수 있다. */
@RestController
class SignupController(private val signupService: SignupService) {
    @GetMapping("/api/invitations/{code}")
    fun preview(@PathVariable code: String): InvitationPreviewResponse =
        signupService.preview(code).let { InvitationPreviewResponse(it.kind, it.tenantName) }

    @PostMapping("/api/invitations/{code}/accept")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun accept(@PathVariable code: String, @Valid @RequestBody request: AcceptInvitationRequest) {
        signupService.accept(
            AcceptInvitationCommand(
                code = code,
                loginId = request.loginId,
                name = request.name.trim(),
                email = request.email.trim(),
                password = request.password,
                newTenant = newTenantOf(request),
            ),
        )
    }

    /** 조직 생성에 필요한 세 값이 모두 왔을 때만 새 조직으로 읽는다. 구성원 초대에는 오지 않는다. */
    private fun newTenantOf(request: AcceptInvitationRequest): NewTenant? {
        val id = request.tenantId ?: return null
        val name = request.tenantName ?: return null
        val timezone = request.timezone ?: return null
        return NewTenant(TenantId(id), name.trim(), timezoneOf(timezone))
    }
}
