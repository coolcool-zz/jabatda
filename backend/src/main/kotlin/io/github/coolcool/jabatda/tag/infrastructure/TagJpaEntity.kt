package io.github.coolcool.jabatda.tag.infrastructure

import io.github.coolcool.jabatda.common.domain.TagTarget
import io.github.coolcool.jabatda.tag.domain.TagColor
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table

/** `tag` 테이블의 한 행. */
@Entity
@Table(name = "tag")
class TagJpaEntity(
    /** DB가 발급한다. 아직 저장하지 않았으면 `null`. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    var id: Long? = null,

    @Column(name = "tenant_id")
    var tenantId: String,

    @Enumerated(EnumType.STRING)
    @Column(name = "target")
    var target: TagTarget,

    @Column(name = "name")
    var name: String,

    @Enumerated(EnumType.STRING)
    @Column(name = "color")
    var color: TagColor,
)
