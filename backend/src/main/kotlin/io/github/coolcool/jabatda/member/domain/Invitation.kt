package io.github.coolcool.jabatda.member.domain

import io.github.coolcool.jabatda.common.domain.Actor
import io.github.coolcool.jabatda.common.domain.InvalidValueException
import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.common.domain.UserId
import java.time.Instant

enum class InvitationKind {
    /** 구성원 초대. 수락한 사람은 그 tenant의 일반 사용자가 된다. */
    MEMBER,

    /** tenant 생성 초대. 수락한 사람은 새 tenant를 만들고 그 tenant의 관리자가 된다. */
    TENANT_CREATION,
}

enum class InvitationStatus {
    ACTIVE,

    /** 폐기됨 */
    REVOKED,

    /** tenant 생성 초대가 쓰임 */
    USED,
}

/** 지금 이 초대를 쓸 수 있는가. 저장되는 상태([InvitationStatus])에 만료 여부를 더해 본 것이다. */
enum class InvitationAvailability {
    /** 수락할 수 있다. */
    USABLE,

    /** tenant 생성 초대가 이미 쓰였다. */
    USED,

    /** 만료 시각이 지났다. */
    EXPIRED,

    /** 폐기되었다. */
    REVOKED,
}

/** 초대 링크에 담기는 추측 불가능한 값. */
@JvmInline
value class InvitationToken(val value: String) {
    init {
        if (value.isBlank() || value.length > MAX_LENGTH) {
            throw InvalidValueException("초대 토큰은 비어 있을 수 없고 ${MAX_LENGTH}자를 넘을 수 없다.")
        }
    }

    companion object {
        const val MAX_LENGTH = 100
    }
}

/**
 * 초대. 가입할 수 있는 링크의 실체다. 링크의 URL 모양은 알지 못하고 토큰만 안다.
 *
 * 자기가 수락될 수 있는 상태인지와, 수락되었을 때 자기 상태를 바꾸는 일까지만 안다.
 * 수락에 따라 `User`, `Member`, `Tenant`를 만드는 일은 도메인 서비스가 맡는다.
 */
class Invitation private constructor(
    kind: InvitationKind,
    tenantId: TenantId?,
    token: InvitationToken,
    expiresAt: Instant?,
    invitedBy: UserId,
    id: Long = 0,
    status: InvitationStatus = InvitationStatus.ACTIVE,
) {
    val id: Long = id

    val kind: InvitationKind = kind

    /** 어느 tenant로의 초대인가. 구성원 초대에만 있고 tenant 생성 초대에는 없다. */
    val tenantId: TenantId? = tenantId

    val token: InvitationToken = token

    /** 만료 시각. 이 시각부터는 수락할 수 없다. `null`이면 만료되지 않는다. */
    val expiresAt: Instant? = expiresAt

    /**
     * 만든 사람의 `User` ID. 기록으로만 쓴다.
     * 만든 사람의 계정이 삭제되어도 초대는 남으므로 더 이상 없는 사용자를 가리킬 수 있다.
     */
    val invitedBy: UserId = invitedBy

    var status: InvitationStatus = status
        private set

    fun isExpired(now: Instant): Boolean = expiresAt != null && !now.isBefore(expiresAt)

    /** [now]에 이 초대를 쓸 수 있는지. 폐기와 사용이 만료보다 먼저다. */
    fun availability(now: Instant): InvitationAvailability =
        when (status) {
            InvitationStatus.REVOKED -> InvitationAvailability.REVOKED
            InvitationStatus.USED -> InvitationAvailability.USED
            InvitationStatus.ACTIVE ->
                if (isExpired(now)) InvitationAvailability.EXPIRED else InvitationAvailability.USABLE
        }

    /** 수락할 수 있는 상태가 아니면 예외를 던진다. 만료되었거나 폐기되었거나 이미 쓰인 초대는 수락할 수 없다. */
    fun requireAcceptable(now: Instant) {
        when (status) {
            InvitationStatus.REVOKED -> throw InvitationRevokedException()
            InvitationStatus.USED -> throw InvitationAlreadyUsedException()
            InvitationStatus.ACTIVE -> if (isExpired(now)) throw InvitationExpiredException()
        }
    }

    /** 종류가 [kind]가 아니거나 수락할 수 있는 상태가 아니면 예외를 던진다. */
    fun requireAcceptable(kind: InvitationKind, now: Instant) {
        if (this.kind != kind) {
            throw InvitationKindMismatchException()
        }
        requireAcceptable(now)
    }

    /**
     * 수락한다. 수락할 수 없는 상태면 예외를 던진다.
     * 구성원 초대는 여러 번 수락할 수 있어 상태가 바뀌지 않고, tenant 생성 초대는 `USED`가 되어 다시 쓸 수 없다.
     */
    fun accept(now: Instant) {
        requireAcceptable(now)
        if (kind == InvitationKind.TENANT_CREATION) {
            status = InvitationStatus.USED
        }
    }

    /**
     * 폐기한다. 만료되지 않는 초대도 폐기할 수 있다. 이미 폐기된 초대는 그대로 두고, 이미 쓰인 초대는 폐기할 수 없다.
     * 구성원 초대는 그 tenant를 관리할 수 있는 사람이, tenant 생성 초대는 전체 관리자가 폐기한다.
     */
    fun revoke(by: Actor) {
        val tenantId = this.tenantId
        if (tenantId != null) by.requireCanManage(tenantId) else by.requireSystemAdmin()
        if (status == InvitationStatus.USED) {
            throw InvitationAlreadyUsedException()
        }
        status = InvitationStatus.REVOKED
    }

    override fun equals(other: Any?): Boolean =
        this === other || (other is Invitation && id != 0L && id == other.id)

    override fun hashCode(): Int = Invitation::class.hashCode()

    companion object {
        /**
         * 구성원 초대를 만든다. 그 tenant를 관리할 수 있는 사람(tenant 관리자, 전체 관리자)만 만들 수 있다.
         * [expiresAt]이 `null`이면 만료되지 않는다.
         */
        fun forMember(
            by: Actor,
            tenantId: TenantId,
            token: InvitationToken,
            expiresAt: Instant?,
            now: Instant,
        ): Invitation {
            by.requireCanManage(tenantId)
            requireFutureExpiry(expiresAt, now)
            return Invitation(InvitationKind.MEMBER, tenantId, token, expiresAt, by.userId)
        }

        /** tenant 생성 초대를 만든다. 전체 관리자만 만들 수 있다. [expiresAt]이 `null`이면 만료되지 않는다. */
        fun forTenantCreation(
            by: Actor,
            token: InvitationToken,
            expiresAt: Instant?,
            now: Instant,
        ): Invitation {
            by.requireSystemAdmin()
            requireFutureExpiry(expiresAt, now)
            return Invitation(InvitationKind.TENANT_CREATION, null, token, expiresAt, by.userId)
        }

        /**
         * 저장되어 있던 값으로 되살린다. 리포지토리 구현만 쓴다.
         * 새로 만드는 것이 아니므로 권한이나 유일성 같은 생성 규칙은 다시 검사하지 않는다.
         */
        fun restore(
            id: Long,
            kind: InvitationKind,
            tenantId: TenantId?,
            token: InvitationToken,
            expiresAt: Instant?,
            invitedBy: UserId,
            status: InvitationStatus,
        ): Invitation = Invitation(kind, tenantId, token, expiresAt, invitedBy, id, status)

        private fun requireFutureExpiry(expiresAt: Instant?, now: Instant) {
            if (expiresAt != null && !expiresAt.isAfter(now)) {
                throw InvalidValueException("초대의 만료 시각은 현재보다 뒤여야 한다.")
            }
        }
    }
}
