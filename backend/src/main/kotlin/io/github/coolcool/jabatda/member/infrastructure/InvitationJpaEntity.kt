package io.github.coolcool.jabatda.member.infrastructure

import io.github.coolcool.jabatda.member.domain.InvitationKind
import io.github.coolcool.jabatda.member.domain.InvitationStatus
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant

/** `invitation` 테이블의 한 행. */
@Entity
@Table(name = "invitation")
class InvitationJpaEntity(
    /** DB가 발급한다. 아직 저장하지 않았으면 `null`. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    var id: Long? = null,

    @Enumerated(EnumType.STRING)
    @Column(name = "kind")
    var kind: InvitationKind,

    /** 구성원 초대에만 있다. */
    @Column(name = "tenant_id")
    var tenantId: String?,

    @Column(name = "token")
    var token: String,

    /** `null`이면 만료되지 않는다. */
    @Column(name = "expires_at")
    var expiresAt: Instant?,

    @Column(name = "invited_by")
    var invitedBy: Long,

    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    var status: InvitationStatus,
)
