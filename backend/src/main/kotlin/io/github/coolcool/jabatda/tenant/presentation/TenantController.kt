package io.github.coolcool.jabatda.tenant.presentation

import io.github.coolcool.jabatda.common.application.Caller
import io.github.coolcool.jabatda.common.application.TenantInfo
import io.github.coolcool.jabatda.common.application.TenantScope
import io.github.coolcool.jabatda.common.presentation.tenantIdOrNotFound
import io.github.coolcool.jabatda.tenant.application.DeleteTenantCommand
import io.github.coolcool.jabatda.tenant.application.RenameTenantCommand
import io.github.coolcool.jabatda.tenant.application.TenantService
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

data class TenantResponse(val id: String, val name: String, val timezone: String) {
    companion object {
        fun from(tenant: TenantInfo) = TenantResponse(tenant.id.value, tenant.name, tenant.timezone.id)
    }
}

data class RenameTenantRequest(
    @field:NotBlank(message = NAME_MESSAGE)
    @field:Size(max = 50, message = NAME_MESSAGE)
    val name: String,
) {
    private companion object {
        const val NAME_MESSAGE = "조직명은 1~50자로 적어야 합니다."
    }
}

@RestController
class TenantController(private val tenantService: TenantService) {
    /** 요청자가 볼 수 있는 조직. 전체 관리자는 전부를, 구성원은 자기 조직 하나를 받는다. */
    @GetMapping("/api/tenants")
    fun list(caller: Caller): List<TenantResponse> = tenantService.listVisibleTo(caller).map(TenantResponse::from)

    @GetMapping("/api/tenants/{tenantId}")
    fun get(scope: TenantScope): TenantResponse = TenantResponse.from(scope.tenant)

    @PutMapping("/api/tenants/{tenantId}")
    fun rename(scope: TenantScope, @Valid @RequestBody request: RenameTenantRequest): TenantResponse =
        TenantResponse.from(tenantService.rename(RenameTenantCommand(scope.actor, scope.tenantId, request.name)))

    /** 조직을 삭제한다. 전체 관리자만 할 수 있다. */
    @DeleteMapping("/api/admin/tenants/{tenantId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun delete(caller: Caller, @PathVariable tenantId: String) {
        tenantService.delete(DeleteTenantCommand(caller.actor, tenantIdOrNotFound(tenantId)))
    }
}
