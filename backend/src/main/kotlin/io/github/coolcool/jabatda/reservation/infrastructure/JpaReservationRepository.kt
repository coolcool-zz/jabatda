package io.github.coolcool.jabatda.reservation.infrastructure

import io.github.coolcool.jabatda.common.domain.MemberId
import io.github.coolcool.jabatda.common.domain.ReservationId
import io.github.coolcool.jabatda.common.domain.ResourceId
import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.reservation.domain.Reservation
import io.github.coolcool.jabatda.reservation.domain.ReservationRepository
import io.github.coolcool.jabatda.reservation.domain.TimeSlot
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.findByIdOrNull
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import java.time.Instant

interface ReservationJpaRepository : JpaRepository<ReservationJpaEntity, Long> {
    /**
     * 구간 [start, end)와 겹치는 예약이 있는가. 시작은 포함하고 끝은 포함하지 않으므로
     * 두 비교 모두 등호가 없다. 끝과 시작이 맞닿은 예약은 겹치지 않는다.
     */
    @Query(
        "select count(r) > 0 from ReservationJpaEntity r " +
            "where r.resourceId = :resourceId and r.startAt < :end and r.endAt > :start",
    )
    fun existsOverlapping(
        @Param("resourceId") resourceId: Long,
        @Param("start") start: Instant,
        @Param("end") end: Instant,
    ): Boolean

    fun countByResourceId(resourceId: Long): Long

    /** 끝 시각이 [instant]보다 뒤인 것. 딱 그 시각에 끝나는 예약은 들어가지 않는다. */
    fun findAllByResourceIdAndEndAtAfter(resourceId: Long, instant: Instant): List<ReservationJpaEntity>

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from ReservationJpaEntity r where r.resourceId = :resourceId")
    fun deleteAllByResourceId(@Param("resourceId") resourceId: Long)

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from ReservationJpaEntity r where r.memberId = :memberId")
    fun deleteAllByMemberId(@Param("memberId") memberId: Long)

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from ReservationJpaEntity r where r.tenantId = :tenantId")
    fun deleteAllByTenantId(@Param("tenantId") tenantId: String)
}

@Repository
class JpaReservationRepository(private val jpa: ReservationJpaRepository) : ReservationRepository {
    override fun findById(id: ReservationId): Reservation? =
        jpa.findByIdOrNull(id.value)?.let(ReservationMapper::toDomain)

    override fun existsOverlapping(resourceId: ResourceId, timeSlot: TimeSlot): Boolean =
        jpa.existsOverlapping(resourceId.value, timeSlot.start, timeSlot.end)

    override fun countByResourceId(resourceId: ResourceId): Long = jpa.countByResourceId(resourceId.value)

    override fun findAllByResourceIdEndingAfter(resourceId: ResourceId, instant: Instant): List<Reservation> =
        jpa.findAllByResourceIdAndEndAtAfter(resourceId.value, instant).map(ReservationMapper::toDomain)

    override fun save(reservation: Reservation): Reservation =
        ReservationMapper.toDomain(jpa.saveAndFlush(ReservationMapper.toEntity(reservation)))

    override fun delete(reservation: Reservation) {
        jpa.deleteById(reservation.id.value)
    }

    override fun deleteAllByResourceId(resourceId: ResourceId) {
        jpa.deleteAllByResourceId(resourceId.value)
    }

    override fun deleteAllByMemberId(memberId: MemberId) {
        jpa.deleteAllByMemberId(memberId.value)
    }

    override fun deleteAllByTenantId(tenantId: TenantId) {
        jpa.deleteAllByTenantId(tenantId.value)
    }
}
