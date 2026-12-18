package io.github.coolcool.jabatda.member.infrastructure

import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.common.domain.UserId
import io.github.coolcool.jabatda.member.domain.Invitation
import io.github.coolcool.jabatda.member.domain.InvitationToken

object InvitationMapper {
    fun toEntity(invitation: Invitation): InvitationJpaEntity =
        InvitationJpaEntity(
            id = invitation.id.takeIf { it != 0L },
            kind = invitation.kind,
            tenantId = invitation.tenantId?.value,
            token = invitation.token.value,
            expiresAt = invitation.expiresAt,
            invitedBy = invitation.invitedBy.value,
            status = invitation.status,
        )

    fun toDomain(entity: InvitationJpaEntity): Invitation =
        Invitation.restore(
            id = checkNotNull(entity.id) { "저장되지 않은 invitation 행은 도메인 객체로 바꿀 수 없다." },
            kind = entity.kind,
            tenantId = entity.tenantId?.let { TenantId(it) },
            token = InvitationToken(entity.token),
            expiresAt = entity.expiresAt,
            invitedBy = UserId(entity.invitedBy),
            status = entity.status,
        )
}
