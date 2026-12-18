package io.github.coolcool.jabatda.tenant.infrastructure

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table

/** `tenant` 테이블의 한 행. 테이블 모양만 표현하며 규칙은 도메인의 `Tenant`가 가진다. */
@Entity
@Table(name = "tenant")
class TenantJpaEntity(
    /** 사람이 직접 입력한 값이며 DB가 발급하지 않는다. */
    @Id
    @Column(name = "id")
    var id: String,

    @Column(name = "name")
    var name: String,

    /** `Asia/Seoul` 같은 지역 이름. */
    @Column(name = "timezone")
    var timezone: String,
)
