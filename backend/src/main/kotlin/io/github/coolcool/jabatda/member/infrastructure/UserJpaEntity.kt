package io.github.coolcool.jabatda.member.infrastructure

import io.github.coolcool.jabatda.member.domain.UserStatus
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table

/** `users` 테이블의 한 행. `user`는 PostgreSQL 예약어라 테이블 이름이 복수형이다. */
@Entity
@Table(name = "users")
class UserJpaEntity(
    /** DB가 발급한다. 아직 저장하지 않았으면 `null`. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    var id: Long? = null,

    @Column(name = "system_admin")
    var systemAdmin: Boolean,

    @Column(name = "login_id")
    var loginId: String,

    @Column(name = "name")
    var name: String,

    @Column(name = "email")
    var email: String,

    /** 해시한 비밀번호. */
    @Column(name = "password")
    var password: String,

    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    var status: UserStatus,

    @Column(name = "failed_login_count")
    var failedLoginCount: Int,

    @Column(name = "must_change_password")
    var mustChangePassword: Boolean,
)
