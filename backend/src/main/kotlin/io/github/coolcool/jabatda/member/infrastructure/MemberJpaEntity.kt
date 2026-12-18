package io.github.coolcool.jabatda.member.infrastructure

import io.github.coolcool.jabatda.common.domain.MemberRole
import jakarta.persistence.CollectionTable
import jakarta.persistence.Column
import jakarta.persistence.ElementCollection
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.Table

/** `member` 테이블의 한 행과, 그 구성원에 붙은 태그(`member_tag`). */
@Entity
@Table(name = "member")
class MemberJpaEntity(
    /** DB가 발급한다. 아직 저장하지 않았으면 `null`. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    var id: Long? = null,

    @Column(name = "tenant_id")
    var tenantId: String,

    @Column(name = "user_id")
    var userId: Long,

    @Enumerated(EnumType.STRING)
    @Column(name = "role")
    var role: MemberRole,

    /** 도메인 객체로 바꿀 때 항상 필요하므로 함께 읽는다. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "member_tag", joinColumns = [JoinColumn(name = "member_id")])
    @Column(name = "tag_id")
    var tagIds: MutableSet<Long> = mutableSetOf(),
)
