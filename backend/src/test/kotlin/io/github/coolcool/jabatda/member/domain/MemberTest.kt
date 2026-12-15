package io.github.coolcool.jabatda.member.domain

import io.github.coolcool.jabatda.common.domain.MemberRole
import io.github.coolcool.jabatda.common.domain.TagId
import io.github.coolcool.jabatda.common.domain.TagNotAttachableException
import io.github.coolcool.jabatda.common.domain.TagRef
import io.github.coolcool.jabatda.common.domain.TagTarget
import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.common.domain.UserId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class MemberTest {

    private val tenantId = TenantId("acme")
    private fun member() = Member(tenantId, UserId(1), MemberRole.MEMBER)
    private fun memberTag(id: Long) = TagRef(TagId(id), tenantId, TagTarget.MEMBER)

    @Test
    fun `역할을 바꿀 수 있다`() {
        val member = member()

        member.changeRole(MemberRole.ADMIN)

        assertTrue(member.isAdmin)
    }

    @Test
    fun `구성원용 태그를 붙이면 이전 태그는 새 목록으로 바뀐다`() {
        val member = member()

        member.replaceTags(listOf(memberTag(1), memberTag(2)))
        member.replaceTags(listOf(memberTag(2), memberTag(3)))

        assertEquals(setOf(TagId(2), TagId(3)), member.tagIds)
    }

    @Test
    fun `자원용 태그는 붙일 수 없고 기존 태그는 그대로다`() {
        val member = member()
        member.replaceTags(listOf(memberTag(1)))

        assertFailsWith<TagNotAttachableException> {
            member.replaceTags(listOf(memberTag(2), TagRef(TagId(3), tenantId, TagTarget.RESOURCE)))
        }
        assertEquals(setOf(TagId(1)), member.tagIds)
    }

    @Test
    fun `다른 tenant의 태그는 붙일 수 없다`() {
        assertFailsWith<TagNotAttachableException> {
            member().replaceTags(listOf(TagRef(TagId(1), TenantId("other"), TagTarget.MEMBER)))
        }
    }

    @Test
    fun `삭제된 태그를 뗀다`() {
        val member = member()
        member.replaceTags(listOf(memberTag(1), memberTag(2)))

        member.removeTag(TagId(1))
        member.removeTag(TagId(99))

        assertEquals(setOf(TagId(2)), member.tagIds)
    }
}
