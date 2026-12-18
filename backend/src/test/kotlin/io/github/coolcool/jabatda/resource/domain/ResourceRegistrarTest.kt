package io.github.coolcool.jabatda.resource.domain

import io.github.coolcool.jabatda.common.domain.TagId
import io.github.coolcool.jabatda.common.domain.Actor
import io.github.coolcool.jabatda.common.domain.MemberId
import io.github.coolcool.jabatda.common.domain.MemberRole
import io.github.coolcool.jabatda.common.domain.PermissionDeniedException
import io.github.coolcool.jabatda.common.domain.ReservationRule
import io.github.coolcool.jabatda.common.domain.ResourceId
import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.common.domain.UserId
import io.github.coolcool.jabatda.common.domain.withGeneratedId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals

class FakeResourceRepository : ResourceRepository {
    val resources = mutableListOf<Resource>()
    private var sequence = 0L

    override fun findById(id: ResourceId): Resource? = resources.find { it.id == id }
    override fun findMaxDisplayOrder(tenantId: TenantId): Int? =
        resources.filter { it.tenantId == tenantId }.maxOfOrNull { it.displayOrder }

    override fun countByTenantId(tenantId: TenantId): Long =
        resources.count { it.tenantId == tenantId }.toLong()

    override fun save(resource: Resource): Resource {
        if (resource.id.value == 0L) {
            resources += resource.withGeneratedId(++sequence)
        }
        return resource
    }

    override fun delete(resource: Resource) {
        resources.removeIf { it.id == resource.id }
    }

    override fun findByIdForUpdate(id: ResourceId): Resource? = findById(id)

    override fun findAllByTenantId(tenantId: TenantId): List<Resource> =
        resources.filter { it.tenantId == tenantId }.sortedBy { it.displayOrder }

    override fun findAllByTagId(tagId: TagId): List<Resource> = resources.filter { tagId in it.tagIds }

    override fun deleteAllByTenantId(tenantId: TenantId) {
        resources.removeIf { it.tenantId == tenantId }
    }
}

class ResourceRegistrarTest {

    private val acme = TenantId("acme")
    private val admin = Actor.TenantMember(UserId(1), acme, MemberId(1), MemberRole.ADMIN)
    private val member = Actor.TenantMember(UserId(2), acme, MemberId(2), MemberRole.MEMBER)

    private val repository = FakeResourceRepository()
    private val registrar = ResourceRegistrar(repository)

    @Test
    fun `새 자원은 표시 순서의 맨 뒤에 놓인다`() {
        val first = registrar.create(admin, acme, "회의실 A")
        val second = registrar.create(admin, acme, "회의실 B", "3층", ReservationRule(60))
        val other = registrar.create(Actor.SystemAdmin(UserId(9)), TenantId("other"), "차량")

        assertEquals(1, first.displayOrder)
        assertEquals(2, second.displayOrder)
        assertEquals(ReservationRule(60), second.rule)
        assertEquals(1, other.displayOrder)
    }

    @Test
    fun `이름이 같은 자원을 만들 수 있다`() {
        val a = registrar.create(admin, acme, "회의실")
        val b = registrar.create(admin, acme, "회의실")

        assertNotEquals(a, b)
        assertEquals(2, repository.resources.size)
    }

    @Test
    fun `tenant를 관리할 수 없으면 자원을 만들거나 순서를 바꿀 수 없다`() {
        val a = registrar.create(admin, acme, "회의실 A")

        assertFailsWith<PermissionDeniedException> { registrar.create(member, acme, "회의실 B") }
        assertFailsWith<PermissionDeniedException> { registrar.reorder(member, acme, listOf(a)) }
    }

    @Test
    fun `준 순서대로 표시 순서를 다시 매긴다`() {
        val a = registrar.create(admin, acme, "회의실 A")
        val b = registrar.create(admin, acme, "회의실 B")
        val c = registrar.create(admin, acme, "회의실 C")

        registrar.reorder(admin, acme, listOf(c, a, b))

        assertEquals(listOf(2, 3, 1), listOf(a, b, c).map { it.displayOrder })
    }

    @Test
    fun `자원 전부를 한 번씩 넣지 않으면 순서를 바꿀 수 없다`() {
        val a = registrar.create(admin, acme, "회의실 A")
        val b = registrar.create(admin, acme, "회의실 B")
        val other = registrar.create(Actor.SystemAdmin(UserId(9)), TenantId("other"), "차량")

        assertFailsWith<ResourceOrderIncompleteException> { registrar.reorder(admin, acme, listOf(b)) }
        assertFailsWith<ResourceOrderIncompleteException> { registrar.reorder(admin, acme, listOf(b, b)) }
        assertFailsWith<ResourceOrderIncompleteException> { registrar.reorder(admin, acme, listOf(b, other)) }
        assertEquals(listOf(1, 2), listOf(a, b).map { it.displayOrder })
    }
}
