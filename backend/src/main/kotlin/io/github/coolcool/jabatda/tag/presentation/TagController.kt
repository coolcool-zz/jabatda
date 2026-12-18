package io.github.coolcool.jabatda.tag.presentation

import io.github.coolcool.jabatda.common.application.TenantScope
import io.github.coolcool.jabatda.common.domain.TagId
import io.github.coolcool.jabatda.common.domain.TagTarget
import io.github.coolcool.jabatda.tag.application.CreateTagCommand
import io.github.coolcool.jabatda.tag.application.DeleteTagCommand
import io.github.coolcool.jabatda.tag.application.UpdateTagCommand
import io.github.coolcool.jabatda.tag.application.TagResult
import io.github.coolcool.jabatda.tag.application.TagService
import io.github.coolcool.jabatda.tag.domain.TagColor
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

private const val NAME_MESSAGE = "태그 이름은 1~30자로 적어야 합니다."

data class TagResponse(val id: Long, val name: String, val color: TagColor) {
    companion object {
        fun from(result: TagResult) = TagResponse(result.id.value, result.name, result.color)
    }
}

data class CreateTagRequest(
    val target: TagTarget,
    @field:NotBlank(message = NAME_MESSAGE)
    @field:Size(max = 30, message = NAME_MESSAGE)
    val name: String,
    /** 주지 않으면 `GRAY`로 만든다. */
    val color: TagColor? = null,
)

data class UpdateTagRequest(
    @field:NotBlank(message = NAME_MESSAGE)
    @field:Size(max = 30, message = NAME_MESSAGE)
    val name: String,
    /** 주지 않으면 색은 그대로 둔다. */
    val color: TagColor? = null,
)

@RestController
@RequestMapping("/api/tenants/{tenantId}/tags")
class TagController(private val tagService: TagService) {
    /** [target]을 주지 않으면 자원용과 구성원용을 모두 돌려준다. */
    @GetMapping
    fun list(scope: TenantScope, @RequestParam(required = false) target: TagTarget?): List<TagResponse> =
        tagService.list(scope.tenantId, target).map(TagResponse::from)

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun create(scope: TenantScope, @Valid @RequestBody request: CreateTagRequest): TagResponse =
        TagResponse.from(
            tagService.create(
                CreateTagCommand(scope.actor, scope.tenantId, request.target, request.name, request.color),
            ),
        )

    @PutMapping("/{tagId}")
    fun update(scope: TenantScope, @PathVariable tagId: Long, @Valid @RequestBody request: UpdateTagRequest): TagResponse =
        TagResponse.from(
            tagService.update(
                UpdateTagCommand(scope.actor, scope.tenantId, TagId(tagId), request.name, request.color),
            ),
        )

    @DeleteMapping("/{tagId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun delete(scope: TenantScope, @PathVariable tagId: Long) {
        tagService.delete(DeleteTagCommand(scope.actor, scope.tenantId, TagId(tagId)))
    }
}
