package io.github.coolcool.jabatda.member.infrastructure

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant

/** `refresh_token` 테이블의 한 행. */
@Entity
@Table(name = "refresh_token")
class RefreshTokenJpaEntity(
    /** DB가 발급한다. 아직 저장하지 않았으면 `null`. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    var id: Long? = null,

    @Column(name = "user_id")
    var userId: Long,

    /** 토큰 원문이 아니라 해시한 값. */
    @Column(name = "token")
    var token: String,

    @Column(name = "expires_at")
    var expiresAt: Instant,
)
