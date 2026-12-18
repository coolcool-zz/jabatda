package io.github.coolcool.jabatda.resource.presentation

import com.fasterxml.jackson.annotation.JsonProperty
import io.github.coolcool.jabatda.common.application.TenantScope
import io.github.coolcool.jabatda.common.domain.ResourceId
import io.github.coolcool.jabatda.common.domain.TagId
import io.github.coolcool.jabatda.common.presentation.RuleBody
import io.github.coolcool.jabatda.resource.application.CreateResourceCommand
import io.github.coolcool.jabatda.resource.application.ListResourcesQuery
import io.github.coolcool.jabatda.resource.application.ReorderResourcesCommand
import io.github.coolcool.jabatda.resource.application.ResourceResult
import io.github.coolcool.jabatda.resource.application.ResourceService
import io.github.coolcool.jabatda.resource.application.ResourceTarget
import io.github.coolcool.jabatda.resource.application.SetResourceActiveCommand
import io.github.coolcool.jabatda.resource.application.UpdateResourceCommand
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

private const val NAME_MESSAGE = "자원 이름은 1~50자로 적어야 합니다."
private const val DESCRIPTION_MESSAGE = "설명은 1000자까지 적을 수 있습니다."

/** [nextRule]은 바꾸기로 해 둔 예약 설정이고 [nextRuleFrom](`yyyy-MM-dd`)부터 적용된다. 없으면 둘 다 `null`이다. */
data class ResourceResponse(
    val id: Long,
    val name: String,
    val description: String,
    val displayOrder: Int,
    @get:JsonProperty("isActive") val isActive: Boolean,
    val tagIds: List<Long>,
    val rule: RuleBody,
    val nextRule: RuleBody?,
    val nextRuleFrom: String?,
) {
    companion object {
        fun from(result: ResourceResult) = ResourceResponse(
            id = result.id.value,
            name = result.name,
            description = result.description,
            displayOrder = result.displayOrder,
            isActive = result.active,
            tagIds = result.tagIds.map { it.value }.sorted(),
            rule = RuleBody.from(result.rule),
            nextRule = result.nextRule?.let(RuleBody::from),
            nextRuleFrom = result.nextRuleFrom?.toString(),
        )
    }
}

/** 자원을 만들 때와 고칠 때 받는 값. */
data class ResourceRequest(
    @field:NotBlank(message = NAME_MESSAGE)
    @field:Size(max = 50, message = NAME_MESSAGE)
    val name: String,
    @field:Size(max = 1000, message = DESCRIPTION_MESSAGE)
    val description: String,
    val tagIds: List<Long>,
    @field:Valid
    val rule: RuleBody,
)

data class SetResourceActiveRequest(@param:JsonProperty("isActive") val isActive: Boolean)

/** 조직의 모든 자원 번호를 보여 줄 순서대로 담는다. */
data class ReorderResourcesRequest(val resourceIds: List<Long>)

@RestController
@RequestMapping("/api/tenants/{tenantId}/resources")
class ResourceController(private val resourceService: ResourceService) {
    /** 표시 순서대로 돌려준다. [includeInactive]가 참이면 비활성 자원도 주며, 조직을 관리할 수 있어야 한다. */
    @GetMapping
    fun list(
        scope: TenantScope,
        @RequestParam(defaultValue = "false") includeInactive: Boolean,
    ): List<ResourceResponse> =
        resourceService.list(ListResourcesQuery(scope.actor, scope.tenantId, includeInactive))
            .map(ResourceResponse::from)

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun create(scope: TenantScope, @Valid @RequestBody request: ResourceRequest): ResourceResponse {
        return ResourceResponse.from(
            resourceService.create(
                CreateResourceCommand(
                    by = scope.actor,
                    tenantId = scope.tenantId,
                    name = request.name,
                    description = request.description,
                    tagIds = request.tagIds.map(::TagId),
                    rule = request.rule.toRule(),
                ),
            ),
        )
    }

    @PutMapping("/{resourceId}")
    fun update(
        scope: TenantScope,
        @PathVariable resourceId: Long,
        @Valid @RequestBody request: ResourceRequest,
    ): ResourceResponse {
        return ResourceResponse.from(
            resourceService.update(
                UpdateResourceCommand(
                    by = scope.actor,
                    tenant = scope.tenant,
                    resourceId = ResourceId(resourceId),
                    name = request.name,
                    description = request.description,
                    tagIds = request.tagIds.map(::TagId),
                    rule = request.rule.toRule(),
                ),
            ),
        )
    }

    @PutMapping("/{resourceId}/active")
    fun setActive(
        scope: TenantScope,
        @PathVariable resourceId: Long,
        @RequestBody request: SetResourceActiveRequest,
    ): ResourceResponse =
        ResourceResponse.from(resourceService.setActive(SetResourceActiveCommand(target(scope, resourceId), request.isActive)))

    @DeleteMapping("/{resourceId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun delete(scope: TenantScope, @PathVariable resourceId: Long) {
        resourceService.delete(target(scope, resourceId))
    }

    @PutMapping("/order")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun reorder(scope: TenantScope, @RequestBody request: ReorderResourcesRequest) {
        resourceService.reorder(
            ReorderResourcesCommand(scope.actor, scope.tenantId, request.resourceIds.map(::ResourceId)),
        )
    }

    private fun target(scope: TenantScope, resourceId: Long) =
        ResourceTarget(scope.actor, scope.tenantId, ResourceId(resourceId))
}
