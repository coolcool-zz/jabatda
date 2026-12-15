package io.github.coolcool.jabatda.common.domain

import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ActorTest {

    private val acme = TenantId("acme")
    private val other = TenantId("other")

    @Test
    fun `전체 관리자는 tenant를 고르지 않아도 모든 tenant를 관리할 수 있다`() {
        val admin = Actor.SystemAdmin(UserId(1))

        assertTrue(admin.canManage(acme))
        assertTrue(admin.canManage(other))
        admin.requireSystemAdmin()
    }

    @Test
    fun `tenant 관리자는 자기 tenant만 관리할 수 있다`() {
        val admin = Actor.TenantMember(UserId(2), acme, MemberId(1), MemberRole.ADMIN)

        assertTrue(admin.canManage(acme))
        assertFalse(admin.canManage(other))
        assertFailsWith<PermissionDeniedException> { admin.requireCanManage(other) }
        assertFailsWith<PermissionDeniedException> { admin.requireSystemAdmin() }
    }

    @Test
    fun `일반 사용자는 자기 tenant도 관리할 수 없다`() {
        val member = Actor.TenantMember(UserId(3), acme, MemberId(2), MemberRole.MEMBER)

        assertFalse(member.canManage(acme))
        assertFailsWith<PermissionDeniedException> { member.requireCanManage(acme) }
    }
}
