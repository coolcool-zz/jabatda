package io.github.coolcool.jabatda

import io.github.coolcool.jabatda.common.domain.Actor
import io.github.coolcool.jabatda.common.domain.MemberId
import io.github.coolcool.jabatda.common.domain.MemberRole
import io.github.coolcool.jabatda.common.domain.ReservationRule
import io.github.coolcool.jabatda.common.domain.ResourceId
import io.github.coolcool.jabatda.common.domain.TagId
import io.github.coolcool.jabatda.common.domain.TagRef
import io.github.coolcool.jabatda.common.domain.TagTarget
import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.common.domain.UserId
import io.github.coolcool.jabatda.member.domain.Email
import io.github.coolcool.jabatda.member.domain.FakePasswordHasher
import io.github.coolcool.jabatda.member.domain.Invitation
import io.github.coolcool.jabatda.member.domain.InvitationStatus
import io.github.coolcool.jabatda.member.domain.InvitationToken
import io.github.coolcool.jabatda.member.domain.LoginId
import io.github.coolcool.jabatda.member.domain.Member
import io.github.coolcool.jabatda.member.domain.RefreshToken
import io.github.coolcool.jabatda.member.domain.User
import io.github.coolcool.jabatda.member.infrastructure.InvitationJpaEntity
import io.github.coolcool.jabatda.member.infrastructure.InvitationMapper
import io.github.coolcool.jabatda.member.infrastructure.MemberJpaEntity
import io.github.coolcool.jabatda.member.infrastructure.MemberMapper
import io.github.coolcool.jabatda.member.infrastructure.RefreshTokenJpaEntity
import io.github.coolcool.jabatda.member.infrastructure.RefreshTokenMapper
import io.github.coolcool.jabatda.member.infrastructure.UserJpaEntity
import io.github.coolcool.jabatda.member.infrastructure.UserMapper
import io.github.coolcool.jabatda.reservation.domain.Reservation
import io.github.coolcool.jabatda.reservation.domain.TimeSlot
import io.github.coolcool.jabatda.reservation.infrastructure.ReservationJpaEntity
import io.github.coolcool.jabatda.reservation.infrastructure.ReservationMapper
import io.github.coolcool.jabatda.resource.domain.Resource
import io.github.coolcool.jabatda.resource.infrastructure.ResourceJpaEntity
import io.github.coolcool.jabatda.resource.infrastructure.ResourceMapper
import io.github.coolcool.jabatda.tag.domain.Tag
import io.github.coolcool.jabatda.tag.domain.TagColor
import io.github.coolcool.jabatda.tag.infrastructure.TagJpaEntity
import io.github.coolcool.jabatda.tag.infrastructure.TagMapper
import io.github.coolcool.jabatda.tenant.domain.Tenant
import io.github.coolcool.jabatda.tenant.infrastructure.TenantJpaEntity
import io.github.coolcool.jabatda.tenant.infrastructure.TenantMapper
import jakarta.persistence.PersistenceException
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * Flyway 마이그레이션이 만든 테이블에 영속성 엔티티가 실제로 저장되고 그대로 읽히는지 확인한다.
 * 기동 때 Hibernate의 스키마 검증(`ddl-auto: validate`)도 함께 거친다.
 */
@DataJpaTest
class PersistenceSchemaTest(
    @Autowired private val em: TestEntityManager,
) {
    private val now = Instant.parse("2026-12-15T00:00:00Z")
    private val acme = TenantId("acme")
    private val admin = Actor.SystemAdmin(UserId(1))

    private fun newUser(loginId: String, email: String): UserJpaEntity =
        UserMapper.toEntity(User.signUp(LoginId(loginId), "홍길동", Email(email), "pass-1234!", FakePasswordHasher))

    /** 저장하고 영속성 컨텍스트를 비워, 다음 조회가 DB에서 읽게 한다. */
    private fun <T : Any> save(entity: T): T {
        val saved = em.persistAndFlush(entity)
        em.clear()
        return saved
    }

    /** DB에서 읽는다. 없으면 테스트가 실패한다. */
    private inline fun <reified T : Any> load(id: Any): T = assertNotNull(em.find(T::class.java, id))

    @Test
    fun `tenant를 저장하고 읽는다`() {
        save(TenantMapper.toEntity(Tenant(acme, "에이크미", ZoneId.of("America/New_York"))))

        val found = TenantMapper.toDomain(load<TenantJpaEntity>("acme"))

        assertEquals("에이크미", found.name)
        assertEquals(ZoneId.of("America/New_York"), found.timezone)
    }

    @Test
    fun `user를 저장하면 ID가 발급되고 읽은 값이 같다`() {
        val id = assertNotNull(save(newUser("hong.gildong", "hong@example.com")).id)

        val found = UserMapper.toDomain(load<UserJpaEntity>(id))

        assertEquals(UserId(id), found.id)
        assertEquals(LoginId("hong.gildong"), found.loginId)
        assertEquals(Email("hong@example.com"), found.email)
        assertEquals(0, found.failedLoginCount)
    }

    @Test
    fun `같은 로그인 ID나 이메일로는 저장되지 않는다`() {
        save(newUser("hong.gildong", "hong@example.com"))

        assertFailsWith<PersistenceException> { save(newUser("hong.gildong", "other@example.com")) }
        em.clear()
        assertFailsWith<PersistenceException> { save(newUser("kim.cheolsu", "hong@example.com")) }
    }

    @Test
    fun `member를 태그와 함께 저장하고, 태그를 바꿔 다시 저장한다`() {
        val member = Member(acme, UserId(7), MemberRole.MEMBER)
        member.replaceTags(listOf(TagRef(TagId(11), acme, TagTarget.MEMBER)))
        val id = assertNotNull(save(MemberMapper.toEntity(member)).id)

        val loaded = MemberMapper.toDomain(load<MemberJpaEntity>(id))
        assertEquals(setOf(TagId(11)), loaded.tagIds)

        loaded.changeRole(MemberRole.ADMIN)
        loaded.replaceTags(listOf(TagRef(TagId(12), acme, TagTarget.MEMBER)))
        em.merge(MemberMapper.toEntity(loaded))
        em.flush()
        em.clear()

        val reloaded = MemberMapper.toDomain(load<MemberJpaEntity>(id))
        assertEquals(MemberRole.ADMIN, reloaded.role)
        assertEquals(setOf(TagId(12)), reloaded.tagIds)
    }

    @Test
    fun `한 사용자의 member는 하나만 저장된다`() {
        save(MemberMapper.toEntity(Member(acme, UserId(7), MemberRole.MEMBER)))

        assertFailsWith<PersistenceException> {
            save(MemberMapper.toEntity(Member(TenantId("other"), UserId(7), MemberRole.MEMBER)))
        }
    }

    @Test
    fun `tenant 생성 초대는 tenant와 만료 시각 없이 저장된다`() {
        val invitation = Invitation.forTenantCreation(admin, InvitationToken("token-1"), null, now)
        val id = assertNotNull(save(InvitationMapper.toEntity(invitation)).id)

        val found = InvitationMapper.toDomain(load<InvitationJpaEntity>(id))

        assertNull(found.tenantId)
        assertNull(found.expiresAt)
        assertEquals(InvitationStatus.ACTIVE, found.status)
    }

    @Test
    fun `초대의 만료 시각은 저장한 순간 그대로 읽힌다`() {
        val expiresAt = now.plus(Duration.ofDays(7))
        val invitation = Invitation.forMember(admin, acme, InvitationToken("token-2"), expiresAt, now)
        val id = assertNotNull(save(InvitationMapper.toEntity(invitation)).id)

        assertEquals(expiresAt, InvitationMapper.toDomain(load<InvitationJpaEntity>(id)).expiresAt)
    }

    @Test
    fun `같은 토큰의 초대나 갱신 토큰은 저장되지 않는다`() {
        save(InvitationMapper.toEntity(Invitation.forTenantCreation(admin, InvitationToken("same"), null, now)))
        assertFailsWith<PersistenceException> {
            save(InvitationMapper.toEntity(Invitation.forTenantCreation(admin, InvitationToken("same"), null, now)))
        }
        em.clear()

        save(RefreshTokenMapper.toEntity(RefreshToken.issue(UserId(7), "hashed", now, Duration.ofDays(14))))
        assertFailsWith<PersistenceException> {
            save(RefreshTokenMapper.toEntity(RefreshToken.issue(UserId(8), "hashed", now, Duration.ofDays(14))))
        }
    }

    @Test
    fun `갱신 토큰을 저장하고 읽는다`() {
        val token = RefreshToken.issue(UserId(7), "hashed", now, Duration.ofDays(14))
        val id = assertNotNull(save(RefreshTokenMapper.toEntity(token)).id)

        val found = RefreshTokenMapper.toDomain(load<RefreshTokenJpaEntity>(id))

        assertEquals(UserId(7), found.userId)
        assertEquals(now.plus(Duration.ofDays(14)), found.expiresAt)
    }

    @Test
    fun `태그는 tenant와 용도와 이름이 모두 같으면 저장되지 않고, 하나라도 다르면 저장된다`() {
        val id = assertNotNull(save(TagMapper.toEntity(Tag(acme, TagTarget.RESOURCE, "3층"))).id)
        assertEquals("3층", TagMapper.toDomain(load<TagJpaEntity>(id)).name)

        save(TagMapper.toEntity(Tag(acme, TagTarget.MEMBER, "3층")))
        save(TagMapper.toEntity(Tag(TenantId("other"), TagTarget.RESOURCE, "3층")))
        assertFailsWith<PersistenceException> { save(TagMapper.toEntity(Tag(acme, TagTarget.RESOURCE, "3층"))) }
    }

    @Test
    fun `태그의 색을 저장하고 읽는다`() {
        val id = assertNotNull(save(TagMapper.toEntity(Tag(acme, TagTarget.RESOURCE, "화상회의", TagColor.GREEN))).id)

        assertEquals(TagColor.GREEN, TagMapper.toDomain(load<TagJpaEntity>(id)).color)
    }

    @Test
    fun `자원을 예약 설정과 함께 저장하고, 바꾸기로 해 둔 설정까지 읽는다`() {
        val rule = ReservationRule(60, LocalTime.of(9, 0), LocalTime.of(18, 0))
        val nextRule = ReservationRule(30, LocalTime.of(8, 30), LocalTime.of(20, 0))
        val resource = Resource(acme, "회의실 A", "창가 쪽", displayOrder = 2, rule = rule)
        resource.changeRule(nextRule, LocalDate.of(2026, 12, 15))
        resource.replaceTags(listOf(TagRef(TagId(21), acme, TagTarget.RESOURCE)))

        val id = assertNotNull(save(ResourceMapper.toEntity(resource)).id)
        val found = ResourceMapper.toDomain(load<ResourceJpaEntity>(id))

        assertEquals(ResourceId(id), found.id)
        assertEquals("창가 쪽", found.description)
        assertEquals(2, found.displayOrder)
        assertEquals(rule, found.rule)
        assertEquals(nextRule, found.nextRule)
        assertEquals(LocalDate.of(2026, 12, 16), found.nextRuleFrom)
        assertEquals(setOf(TagId(21)), found.tagIds)
    }

    @Test
    fun `예약을 저장하고 읽는다`() {
        val timeSlot = TimeSlot(now, now.plus(Duration.ofMinutes(90)))
        val reservation = Reservation(acme, ResourceId(4), MemberId(3), timeSlot, "주간 회의")

        val id = assertNotNull(save(ReservationMapper.toEntity(reservation)).id)
        val found = ReservationMapper.toDomain(load<ReservationJpaEntity>(id))

        assertEquals(timeSlot, found.timeSlot)
        assertEquals("주간 회의", found.memo)
        assertEquals(MemberId(3), found.memberId)
    }

    @Test
    fun `시작이 끝보다 앞서지 않는 예약 행은 DB가 거절한다`() {
        val entity = ReservationJpaEntity(
            tenantId = "acme", resourceId = 4, memberId = 3, startAt = now, endAt = now, memo = "",
        )

        assertFailsWith<PersistenceException> { save(entity) }
    }
}
