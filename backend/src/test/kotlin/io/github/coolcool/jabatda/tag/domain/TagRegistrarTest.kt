package io.github.coolcool.jabatda.tag.domain

import io.github.coolcool.jabatda.common.domain.Actor
import io.github.coolcool.jabatda.common.domain.MemberId
import io.github.coolcool.jabatda.common.domain.MemberRole
import io.github.coolcool.jabatda.common.domain.PermissionDeniedException
import io.github.coolcool.jabatda.common.domain.TagId
import io.github.coolcool.jabatda.common.domain.TagTarget
import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.common.domain.UserId
import io.github.coolcool.jabatda.common.domain.withGeneratedId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals

class FakeTagRepository : TagRepository {
    val tags = mutableListOf<Tag>()
    private var sequence = 0L

    override fun findById(id: TagId): Tag? = tags.find { it.id == id }
    override fun existsByTenantIdAndTargetAndName(tenantId: TenantId, target: TagTarget, name: String): Boolean =
        tags.any { it.tenantId == tenantId && it.target == target && it.name == name }

    override fun save(tag: Tag): Tag {
        if (tag.id.value == 0L) {
            tags += tag.withGeneratedId(++sequence)
        }
        return tag
    }

    override fun delete(tag: Tag) {
        tags.removeIf { it.id == tag.id }
    }

    override fun findAllByTenantIdAndTarget(tenantId: TenantId, target: TagTarget): List<Tag> =
        tags.filter { it.tenantId == tenantId && it.target == target }

    override fun findAllByIds(ids: Collection<TagId>): List<Tag> = tags.filter { it.id in ids }

    override fun deleteAllByTenantId(tenantId: TenantId) {
        tags.removeIf { it.tenantId == tenantId }
    }
}

class TagRegistrarTest {

    private val acme = TenantId("acme")
    private val admin = Actor.TenantMember(UserId(1), acme, MemberId(1), MemberRole.ADMIN)
    private val member = Actor.TenantMember(UserId(2), acme, MemberId(2), MemberRole.MEMBER)

    private val repository = FakeTagRepository()
    private val registrar = TagRegistrar(repository)

    @Test
    fun `태그를 만들어 저장한다`() {
        val tag = registrar.create(admin, acme, TagTarget.RESOURCE, " 3층 ")

        assertEquals("3층", tag.name)
        assertEquals(tag, repository.findById(tag.id))
    }

    @Test
    fun `색을 고르지 않으면 회색이고, 고른 색은 나중에 바꿀 수 있다`() {
        val plain = registrar.create(admin, acme, TagTarget.RESOURCE, "3층")
        val colored = registrar.create(admin, acme, TagTarget.RESOURCE, "4층", TagColor.BLUE)

        registrar.changeColor(admin, colored, TagColor.RED)

        assertEquals(TagColor.GRAY, plain.color)
        assertEquals(TagColor.RED, colored.color)
    }

    @Test
    fun `같은 tenant에 용도와 이름이 같은 태그는 만들 수 없다`() {
        registrar.create(admin, acme, TagTarget.RESOURCE, "A팀")

        assertFailsWith<TagNameAlreadyUsedException> { registrar.create(admin, acme, TagTarget.RESOURCE, " A팀 ") }
    }

    @Test
    fun `용도나 tenant가 다르면 같은 이름의 태그를 만들 수 있다`() {
        val resourceTag = registrar.create(admin, acme, TagTarget.RESOURCE, "A팀")
        val memberTag = registrar.create(admin, acme, TagTarget.MEMBER, "A팀")
        val otherTenantTag = registrar.create(Actor.SystemAdmin(UserId(9)), TenantId("other"), TagTarget.RESOURCE, "A팀")

        assertNotEquals(resourceTag, memberTag)
        assertNotEquals(resourceTag, otherTenantTag)
        assertEquals(3, repository.tags.size)
    }

    @Test
    fun `tenant를 관리할 수 없으면 태그를 만들거나 이름과 색을 바꿀 수 없다`() {
        val tag = registrar.create(admin, acme, TagTarget.RESOURCE, "A팀")

        assertFailsWith<PermissionDeniedException> { registrar.create(member, acme, TagTarget.RESOURCE, "B팀") }
        assertFailsWith<PermissionDeniedException> { registrar.rename(member, tag, "B팀") }
        assertFailsWith<PermissionDeniedException> { registrar.changeColor(member, tag, TagColor.RED) }
        assertEquals(TagColor.GRAY, tag.color)
        assertEquals("A팀", tag.name)
    }

    @Test
    fun `이미 있는 이름으로는 바꿀 수 없고 자기 이름 그대로는 괜찮다`() {
        val a = registrar.create(admin, acme, TagTarget.RESOURCE, "A팀")
        registrar.create(admin, acme, TagTarget.RESOURCE, "B팀")

        assertFailsWith<TagNameAlreadyUsedException> { registrar.rename(admin, a, "B팀") }
        registrar.rename(admin, a, "A팀")
        registrar.rename(admin, a, "C팀")

        assertEquals("C팀", a.name)
    }
}
