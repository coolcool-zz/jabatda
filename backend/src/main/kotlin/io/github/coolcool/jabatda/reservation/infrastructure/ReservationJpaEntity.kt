package io.github.coolcool.jabatda.reservation.infrastructure

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant

/** `reservation` 테이블의 한 행. */
@Entity
@Table(name = "reservation")
class ReservationJpaEntity(
    /** DB가 발급한다. 아직 저장하지 않았으면 `null`. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    var id: Long? = null,

    @Column(name = "tenant_id")
    var tenantId: String,

    @Column(name = "resource_id")
    var resourceId: Long,

    @Column(name = "member_id")
    var memberId: Long,

    /** 예약 시간의 시작. 이 시각을 포함한다. */
    @Column(name = "start_at")
    var startAt: Instant,

    /** 예약 시간의 끝. 이 시각은 포함하지 않는다. */
    @Column(name = "end_at")
    var endAt: Instant,

    @Column(name = "memo")
    var memo: String,
)
