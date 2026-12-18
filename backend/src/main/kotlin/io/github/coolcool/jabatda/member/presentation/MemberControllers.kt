package io.github.coolcool.jabatda.member.presentation

import io.github.coolcool.jabatda.common.application.Caller
import io.github.coolcool.jabatda.common.application.TenantScope
import io.github.coolcool.jabatda.common.domain.MemberId
import io.github.coolcool.jabatda.common.domain.TagId
import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.common.domain.UserId
import io.github.coolcool.jabatda.common.presentation.timezoneOf
import io.github.coolcool.jabatda.member.application.ChangeMemberRoleCommand
import io.github.coolcool.jabatda.member.application.CreateInvitationCommand
import io.github.coolcool.jabatda.member.application.CreateSystemAdminCommand
import io.github.coolcool.jabatda.member.application.CreateTenantCommand
import io.github.coolcool.jabatda.member.application.InvitationService
import io.github.coolcool.jabatda.member.application.ListInvitationsQuery
import io.github.coolcool.jabatda.member.application.MemberService
import io.github.coolcool.jabatda.member.application.MemberTarget
import io.github.coolcool.jabatda.member.application.ReplaceMemberTagsCommand
import io.github.coolcool.jabatda.member.application.RevokeInvitationCommand
import io.github.coolcool.jabatda.member.application.SystemAdminService
import io.github.coolcool.jabatda.member.application.SystemAdminTarget
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

/** 조직 관리자가 구성원과 구성원 초대 링크를 관리한다. */
@RestController
@RequestMapping("/api/tenants/{tenantId}")
class MemberController(
    private val memberService: MemberService,
    private val invitationService: InvitationService,
) {
    @GetMapping("/members")
    fun list(scope: TenantScope): List<MemberResponse> =
        memberService.list(scope.actor, scope.tenantId).map(MemberResponse::from)

    @PutMapping("/members/{memberId}/role")
    fun changeRole(
        scope: TenantScope,
        @PathVariable memberId: Long,
        @RequestBody request: ChangeMemberRoleRequest,
    ): MemberResponse =
        MemberResponse.from(memberService.changeRole(ChangeMemberRoleCommand(target(scope, memberId), request.role)))

    @PutMapping("/members/{memberId}/tags")
    fun replaceTags(
        scope: TenantScope,
        @PathVariable memberId: Long,
        @RequestBody request: ReplaceMemberTagsRequest,
    ): MemberResponse = MemberResponse.from(
        memberService.replaceTags(ReplaceMemberTagsCommand(target(scope, memberId), request.tagIds.map(::TagId))),
    )

    @PostMapping("/members/{memberId}/password-reset")
    fun resetPassword(scope: TenantScope, @PathVariable memberId: Long): TemporaryPasswordResponse =
        TemporaryPasswordResponse(memberService.resetPassword(target(scope, memberId)))

    @DeleteMapping("/members/{memberId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun delete(scope: TenantScope, @PathVariable memberId: Long) {
        memberService.delete(target(scope, memberId))
    }

    @GetMapping("/invitations")
    fun listInvitations(scope: TenantScope): List<InvitationResponse> =
        invitationService.list(ListInvitationsQuery(scope.actor, scope.tenantId)).map(InvitationResponse::from)

    @PostMapping("/invitations")
    @ResponseStatus(HttpStatus.CREATED)
    fun createInvitation(scope: TenantScope, @Valid @RequestBody request: CreateInvitationRequest): InvitationResponse =
        InvitationResponse.from(
            invitationService.create(CreateInvitationCommand(scope.actor, scope.tenantId, request.expiresInDays)),
        )

    @DeleteMapping("/invitations/{code}")
    fun revokeInvitation(scope: TenantScope, @PathVariable code: String): InvitationResponse =
        InvitationResponse.from(invitationService.revoke(RevokeInvitationCommand(scope.actor, scope.tenantId, code)))

    private fun target(scope: TenantScope, memberId: Long) = MemberTarget(scope.actor, scope.tenantId, MemberId(memberId))
}

/** 전체 관리자만 쓰는 기능 가운데 계정과 초대에 관한 것: 조직 만들기, 조직 생성 초대 링크, 전체 관리자 계정. */
@RestController
@RequestMapping("/api/admin")
class SystemAdminController(
    private val systemAdminService: SystemAdminService,
    private val invitationService: InvitationService,
) {
    @PostMapping("/tenants")
    @ResponseStatus(HttpStatus.CREATED)
    fun createTenant(caller: Caller, @Valid @RequestBody request: CreateTenantRequest): TemporaryPasswordResponse {
        return TemporaryPasswordResponse(
            systemAdminService.createTenant(
                CreateTenantCommand(
                    by = caller.actor,
                    tenantId = TenantId(request.id),
                    tenantName = request.name.trim(),
                    timezone = timezoneOf(request.timezone),
                    admin = request.admin.toCommand(),
                ),
            ),
        )
    }

    @GetMapping("/tenant-invitations")
    fun listInvitations(caller: Caller): List<InvitationResponse> =
        invitationService.list(ListInvitationsQuery(caller.actor, null)).map(InvitationResponse::from)

    @PostMapping("/tenant-invitations")
    @ResponseStatus(HttpStatus.CREATED)
    fun createInvitation(caller: Caller, @Valid @RequestBody request: CreateInvitationRequest): InvitationResponse =
        InvitationResponse.from(
            invitationService.create(CreateInvitationCommand(caller.actor, null, request.expiresInDays)),
        )

    @DeleteMapping("/tenant-invitations/{code}")
    fun revokeInvitation(caller: Caller, @PathVariable code: String): InvitationResponse =
        InvitationResponse.from(invitationService.revoke(RevokeInvitationCommand(caller.actor, null, code)))

    @GetMapping("/admins")
    fun listAdmins(caller: Caller): List<SystemAdminResponse> =
        systemAdminService.list(caller.actor).map(SystemAdminResponse::from)

    @PostMapping("/admins")
    @ResponseStatus(HttpStatus.CREATED)
    fun createAdmin(caller: Caller, @Valid @RequestBody request: NewAccountRequest): TemporaryPasswordResponse =
        TemporaryPasswordResponse(
            systemAdminService.create(CreateSystemAdminCommand(caller.actor, request.toCommand())),
        )

    @PostMapping("/admins/{userId}/password-reset")
    fun resetPassword(caller: Caller, @PathVariable userId: Long): TemporaryPasswordResponse =
        TemporaryPasswordResponse(systemAdminService.resetPassword(SystemAdminTarget(caller.actor, UserId(userId))))

    @DeleteMapping("/admins/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun deleteAdmin(caller: Caller, @PathVariable userId: Long) {
        systemAdminService.delete(SystemAdminTarget(caller.actor, UserId(userId)))
    }
}
