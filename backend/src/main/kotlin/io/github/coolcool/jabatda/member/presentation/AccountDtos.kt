package io.github.coolcool.jabatda.member.presentation

import com.fasterxml.jackson.annotation.JsonProperty
import io.github.coolcool.jabatda.common.application.Caller
import io.github.coolcool.jabatda.common.application.TenantInfo
import io.github.coolcool.jabatda.common.domain.MemberRole
import io.github.coolcool.jabatda.common.presentation.EMAIL_MESSAGE
import io.github.coolcool.jabatda.common.presentation.EMAIL_PATTERN
import io.github.coolcool.jabatda.common.presentation.IDENTIFIER_PATTERN
import io.github.coolcool.jabatda.common.presentation.LOGIN_ID_MESSAGE
import io.github.coolcool.jabatda.common.presentation.PASSWORD_MESSAGE
import io.github.coolcool.jabatda.common.presentation.PASSWORD_PATTERN
import io.github.coolcool.jabatda.common.presentation.TENANT_ID_MESSAGE
import io.github.coolcool.jabatda.member.application.InvitationResult
import io.github.coolcool.jabatda.member.application.MemberResult
import io.github.coolcool.jabatda.member.application.NewAccountCommand
import io.github.coolcool.jabatda.member.application.SystemAdminResult
import io.github.coolcool.jabatda.member.domain.InvitationAvailability
import io.github.coolcool.jabatda.member.domain.InvitationKind
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import java.time.Instant

private const val NAME_MESSAGE = "이름은 1~50자로 적어야 합니다."
private const val TENANT_NAME_MESSAGE = "조직명은 1~50자로 적어야 합니다."

data class LoginRequest(val loginId: String, val password: String)

data class AccessTokenResponse(val accessToken: String)

data class TenantBody(val id: String, val name: String, val timezone: String) {
    companion object {
        fun from(tenant: TenantInfo) = TenantBody(tenant.id.value, tenant.name, tenant.timezone.id)
    }
}

/** [role]은 `SYSTEM_ADMIN`, `ADMIN`, `MEMBER` 중 하나다. 전체 관리자는 [tenant]와 [memberId]가 `null`이다. */
data class MeResponse(
    val userId: Long,
    val loginId: String,
    val name: String,
    val email: String,
    val role: String,
    val mustChangePassword: Boolean,
    val tenant: TenantBody?,
    val memberId: Long?,
) {
    companion object {
        private const val SYSTEM_ADMIN = "SYSTEM_ADMIN"

        fun from(caller: Caller, tenant: TenantInfo?) = MeResponse(
            userId = caller.userId.value,
            loginId = caller.loginId,
            name = caller.name,
            email = caller.email,
            role = if (caller.systemAdmin) SYSTEM_ADMIN else caller.membership?.role?.name ?: MemberRole.MEMBER.name,
            mustChangePassword = caller.mustChangePassword,
            tenant = tenant?.let(TenantBody::from),
            memberId = caller.membership?.takeUnless { caller.systemAdmin }?.memberId?.value,
        )
    }
}

data class ChangePasswordRequest(
    val currentPassword: String,
    @field:Size(min = 8, max = 64, message = PASSWORD_MESSAGE)
    @field:Pattern(regexp = PASSWORD_PATTERN, message = PASSWORD_MESSAGE)
    val newPassword: String,
)

data class WithdrawRequest(val password: String)

/** [tenantName]은 구성원 초대에만 있다. */
data class InvitationPreviewResponse(val kind: InvitationKind, val tenantName: String?)

/** 조직 생성 초대를 수락할 때는 [tenantId], [tenantName], [timezone]을 함께 보낸다. */
data class AcceptInvitationRequest(
    @field:Pattern(regexp = IDENTIFIER_PATTERN, message = LOGIN_ID_MESSAGE)
    val loginId: String,
    @field:NotBlank(message = NAME_MESSAGE)
    @field:Size(max = 50, message = NAME_MESSAGE)
    val name: String,
    @field:Size(min = 8, max = 64, message = PASSWORD_MESSAGE)
    @field:Pattern(regexp = PASSWORD_PATTERN, message = PASSWORD_MESSAGE)
    val password: String,
    @field:Size(max = 254, message = EMAIL_MESSAGE)
    @field:Pattern(regexp = EMAIL_PATTERN, message = EMAIL_MESSAGE)
    val email: String,
    @field:Pattern(regexp = IDENTIFIER_PATTERN, message = TENANT_ID_MESSAGE)
    val tenantId: String? = null,
    @field:Size(max = 50, message = TENANT_NAME_MESSAGE)
    val tenantName: String? = null,
    val timezone: String? = null,
)

data class NewAccountRequest(
    @field:Pattern(regexp = IDENTIFIER_PATTERN, message = LOGIN_ID_MESSAGE)
    val loginId: String,
    @field:NotBlank(message = NAME_MESSAGE)
    @field:Size(max = 50, message = NAME_MESSAGE)
    val name: String,
    @field:Size(max = 254, message = EMAIL_MESSAGE)
    @field:Pattern(regexp = EMAIL_PATTERN, message = EMAIL_MESSAGE)
    val email: String,
) {
    fun toCommand() = NewAccountCommand(loginId, name.trim(), email.trim())
}

data class CreateTenantRequest(
    @field:Pattern(regexp = IDENTIFIER_PATTERN, message = TENANT_ID_MESSAGE)
    val id: String,
    @field:NotBlank(message = TENANT_NAME_MESSAGE)
    @field:Size(max = 50, message = TENANT_NAME_MESSAGE)
    val name: String,
    val timezone: String,
    @field:Valid
    val admin: NewAccountRequest,
)

data class TemporaryPasswordResponse(val temporaryPassword: String)

data class SystemAdminResponse(
    val userId: Long,
    val loginId: String,
    val name: String,
    val email: String,
    @get:JsonProperty("isLocked") val isLocked: Boolean,
    @get:JsonProperty("isSelf") val isSelf: Boolean,
    @get:JsonProperty("isInitial") val isInitial: Boolean,
) {
    companion object {
        fun from(result: SystemAdminResult) = SystemAdminResponse(
            result.userId.value, result.loginId, result.name, result.email, result.locked, result.self, result.initial,
        )
    }
}

/** [expiresInDays]가 `null`이면 만료되지 않는 초대 링크다. */
data class CreateInvitationRequest(
    @field:Min(1, message = EXPIRY_MESSAGE)
    @field:Max(365, message = EXPIRY_MESSAGE)
    val expiresInDays: Int?,
) {
    private companion object {
        const val EXPIRY_MESSAGE = "유효 기간은 1일에서 365일 사이로 정해야 합니다."
    }
}

/** [status]는 `USABLE`, `USED`, `EXPIRED`, `REVOKED` 중 하나다. */
data class InvitationResponse(val code: String, val expiresAt: Instant?, val status: InvitationAvailability) {
    companion object {
        fun from(result: InvitationResult) = InvitationResponse(result.code, result.expiresAt, result.availability)
    }
}

data class MemberResponse(
    val id: Long,
    val loginId: String,
    val name: String,
    val email: String,
    val role: MemberRole,
    val tagIds: List<Long>,
    @get:JsonProperty("isLocked") val isLocked: Boolean,
    @get:JsonProperty("isSelf") val isSelf: Boolean,
) {
    companion object {
        fun from(result: MemberResult) = MemberResponse(
            id = result.id.value,
            loginId = result.loginId,
            name = result.name,
            email = result.email,
            role = result.role,
            tagIds = result.tagIds.map { it.value }.sorted(),
            isLocked = result.locked,
            isSelf = result.self,
        )
    }
}

data class ChangeMemberRoleRequest(val role: MemberRole)

data class ReplaceMemberTagsRequest(val tagIds: List<Long>)
