package io.github.coolcool.jabatda.api

import org.junit.jupiter.api.Test
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

/** 구성원 관리, 전체 관리자 계정, 조직 삭제. */
class MemberApiTest : ApiTestSupport() {
    @Test
    fun `구성원 목록은 가입한 순서대로 나오고 자기 자신을 표시한다`() {
        val tenant = newTenant()
        val loginId = unique("usr")
        val member = memberIdOf(newMember(tenant, loginId))

        send("GET", "${tenant.path}/members", tenant.admin)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].loginId").value(tenant.adminLoginId))
            .andExpect(jsonPath("$[0].role").value("ADMIN"))
            .andExpect(jsonPath("$[0].isSelf").value(true))
            .andExpect(jsonPath("$[1].id").value(member))
            .andExpect(jsonPath("$[1].loginId").value(loginId))
            .andExpect(jsonPath("$[1].email").value("$loginId@example.com"))
            .andExpect(jsonPath("$[1].role").value("MEMBER"))
            .andExpect(jsonPath("$[1].isSelf").value(false))
            .andExpect(jsonPath("$[1].isLocked").value(false))
    }

    @Test
    fun `조직에 한 명뿐인 관리자는 역할을 빼거나 삭제할 수 없다`() {
        val tenant = newTenant()
        val admin = memberIdOf(tenant.admin)
        val memberSession = newMember(tenant)
        val member = memberIdOf(memberSession)

        send("PUT", "${tenant.path}/members/$admin/role", tenant.admin, """{"role":"MEMBER"}""")
            .andExpectRejected(409, "LAST_ADMIN")
        send("DELETE", "${tenant.path}/members/$admin", systemAdmin()).andExpectRejected(409, "LAST_ADMIN")

        send("PUT", "${tenant.path}/members/$member/role", tenant.admin, """{"role":"ADMIN"}""")
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.role").value("ADMIN"))
        // 역할은 다음 요청부터 바로 반영된다.
        send("GET", "${tenant.path}/members", memberSession).andExpect(status().isOk)
        send("PUT", "${tenant.path}/members/$admin/role", memberSession, """{"role":"MEMBER"}""")
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.isSelf").value(false))
        send("GET", "${tenant.path}/members", tenant.admin).andExpectRejected(403, "FORBIDDEN")
        send("PUT", "${tenant.path}/members/$member/role", memberSession, """{"role":"OWNER"}""")
            .andExpectRejected(400, "BAD_REQUEST")
    }

    @Test
    fun `구성원을 내보내면 계정과 그 사람의 예약이 사라진다`() {
        val tenant = newTenant()
        val loginId = unique("usr")
        val session = newMember(tenant, loginId)
        val member = memberIdOf(session)
        val resource = newResource(tenant)
        reserve(tenant, session, resource, seoul(1, "10:00"), seoul(1, "11:00")).andExpect(status().isCreated)

        send("DELETE", "${tenant.path}/members/${memberIdOf(tenant.admin)}", tenant.admin).andExpectRejected(403, "FORBIDDEN")
        send("DELETE", "${tenant.path}/members/$member", tenant.admin).andExpect(status().isNoContent)

        send("GET", "${tenant.path}/members", tenant.admin).andExpect(jsonPath("$.length()").value(1))
        send("GET", "${tenant.path}/resources/$resource/reservation-count", tenant.admin)
            .andExpect(jsonPath("$.count").value(0))
        tryLogin(loginId, PASSWORD).andExpectRejected(401, "INVALID_CREDENTIALS")
        send("POST", "/api/auth/refresh", session).andExpectRejected(401, "UNAUTHENTICATED")
        send("DELETE", "${tenant.path}/members/$member", tenant.admin).andExpectRejected(404, "NOT_FOUND")
    }

    @Test
    fun `구성원에게는 그 조직의 구성원용 태그만 붙일 수 있다`() {
        val tenant = newTenant()
        val member = memberIdOf(newMember(tenant))
        fun tag(target: String, name: String) =
            send("POST", "${tenant.path}/tags", tenant.admin, """{"target":"$target","name":"$name"}""").body()["id"].asLong()
        val team = tag("MEMBER", "개발팀")
        val floor = tag("RESOURCE", "3층")

        send("PUT", "${tenant.path}/members/$member/tags", tenant.admin, """{"tagIds":[$floor]}""")
            .andExpectRejected(400, "BAD_REQUEST")
        send("PUT", "${tenant.path}/members/$member/tags", tenant.admin, """{"tagIds":[999999]}""")
            .andExpectRejected(400, "BAD_REQUEST")
        send("PUT", "${tenant.path}/members/$member/tags", tenant.admin, """{"tagIds":[$team]}""")
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.tagIds.length()").value(1))
        send("PUT", "${tenant.path}/members/$member/tags", tenant.admin, """{"tagIds":[]}""")
            .andExpect(jsonPath("$.tagIds.length()").value(0))
    }

    @Test
    fun `비밀번호를 초기화하면 잠금이 풀린다`() {
        val tenant = newTenant()
        val loginId = unique("usr")
        val member = memberIdOf(newMember(tenant, loginId))
        repeat(6) { tryLogin(loginId, "Wrong-pass-1") }
        send("GET", "${tenant.path}/members", tenant.admin).andExpect(jsonPath("$[?(@.id == $member)].isLocked").value(true))

        val temporaryPassword = send("POST", "${tenant.path}/members/$member/password-reset", tenant.admin)
            .andExpect(status().isOk).body()["temporaryPassword"].asString()

        send("GET", "${tenant.path}/members", tenant.admin).andExpect(jsonPath("$[?(@.id == $member)].isLocked").value(false))
        tryLogin(loginId, PASSWORD).andExpectRejected(401, "INVALID_CREDENTIALS")
        login(loginId, temporaryPassword)
    }

    @Test
    fun `전체 관리자 계정을 만들고 초기화하고 삭제한다`() {
        val admin = systemAdmin()
        val loginId = unique("sys")
        val temporaryPassword = send(
            "POST", "/api/admin/admins", admin,
            """{"loginId":"$loginId","name":"새 관리자","email":"$loginId@example.com"}""",
        ).andExpect(status().isCreated).body()["temporaryPassword"].asString()
        val created = send("GET", "/api/me", login(loginId, temporaryPassword))
            .andExpect(jsonPath("$.role").value("SYSTEM_ADMIN"))
            .andExpect(jsonPath("$.mustChangePassword").value(true))
            .body()["userId"].asLong()
        val initial = send("GET", "/api/me", admin).body()["userId"].asLong()

        send("GET", "/api/admin/admins", admin)
            .andExpect(jsonPath("$[?(@.userId == $initial)].isInitial").value(true))
            .andExpect(jsonPath("$[?(@.userId == $initial)].isSelf").value(true))
            .andExpect(jsonPath("$[?(@.userId == $created)].isInitial").value(false))
            .andExpect(jsonPath("$[?(@.userId == $created)].isSelf").value(false))

        send("POST", "/api/admin/admins/$initial/password-reset", admin).andExpectRejected(403, "FORBIDDEN")
        send("POST", "/api/admin/admins/$created/password-reset", admin)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.temporaryPassword").isNotEmpty)
        send("POST", "/api/admin/admins", admin, """{"loginId":"$loginId","name":"겹침","email":"x-$loginId@example.com"}""")
            .andExpectRejected(409, "LOGIN_ID_TAKEN")

        send("DELETE", "/api/admin/admins/$created", admin).andExpect(status().isNoContent)
        send("DELETE", "/api/admin/admins/$created", admin).andExpectRejected(404, "NOT_FOUND")
        tryLogin(loginId, temporaryPassword).andExpectRejected(401, "INVALID_CREDENTIALS")
    }

    @Test
    fun `최초 전체 관리자는 삭제할 수 없고 조직의 구성원은 전체 관리자 기능의 대상이 아니다`() {
        val admin = systemAdmin()
        val tenant = newTenant()
        val loginId = unique("sys")
        val other = login(
            loginId,
            send(
                "POST", "/api/admin/admins", admin,
                """{"loginId":"$loginId","name":"다른 관리자","email":"$loginId@example.com"}""",
            ).body()["temporaryPassword"].asString(),
        )
        send("POST", "/api/me/password", other, """{"currentPassword":"${
            send("POST", "/api/admin/admins/${send("GET", "/api/me", other).body()["userId"].asLong()}/password-reset", admin)
                .body()["temporaryPassword"].asString()
        }","newPassword":"$PASSWORD"}""").andExpect(status().isNoContent)
        val otherAdmin = login(loginId, PASSWORD)
        val initial = send("GET", "/api/me", admin).body()["userId"].asLong()
        val tenantAdminUser = send("GET", "/api/me", tenant.admin).body()["userId"].asLong()

        send("DELETE", "/api/admin/admins/$initial", otherAdmin).andExpectRejected(409, "INITIAL_ADMIN")
        send("DELETE", "/api/admin/admins/$tenantAdminUser", admin).andExpectRejected(404, "NOT_FOUND")
        send("POST", "/api/admin/admins/$tenantAdminUser/password-reset", admin).andExpectRejected(404, "NOT_FOUND")
    }

    @Test
    fun `조직을 직접 만들 때 입력이 틀리거나 겹치면 아무것도 만들어지지 않는다`() {
        val admin = systemAdmin()
        val existing = newTenant()
        fun create(id: String, timezone: String, adminLoginId: String) = send(
            "POST", "/api/admin/tenants", admin,
            """{"id":"$id","name":"조직","timezone":"$timezone",
               "admin":{"loginId":"$adminLoginId","name":"관리자","email":"$adminLoginId@example.com"}}""",
        )
        val id = unique("org")

        create(existing.id, "Asia/Seoul", unique("adm")).andExpectRejected(409, "TENANT_ID_TAKEN")
        create(id, "Asia/Seoul", existing.adminLoginId).andExpectRejected(409, "LOGIN_ID_TAKEN")
        create(id, "KST", unique("adm")).andExpectRejected(422, "INVALID_TIMEZONE")
        create("Bad Id", "Asia/Seoul", unique("adm")).andExpectRejected(422, "INVALID_INPUT")
        create(id, "Asia/Seoul", "Bad Id").andExpectRejected(422, "INVALID_INPUT")
        send("GET", "/api/tenants/$id", admin).andExpectRejected(404, "NOT_FOUND")
    }

    @Test
    fun `조직을 삭제하면 구성원 계정, 자원, 태그, 예약, 초대 링크가 모두 사라진다`() {
        val tenant = newTenant()
        val other = newTenant()
        val loginId = unique("usr")
        val member = newMember(tenant, loginId)
        val resource = newResource(tenant)
        reserve(tenant, member, resource, seoul(1, "10:00"), seoul(1, "11:00")).andExpect(status().isCreated)
        send("POST", "${tenant.path}/tags", tenant.admin, """{"target":"RESOURCE","name":"3층"}""")
        val code = send("POST", "${tenant.path}/invitations", tenant.admin, """{"expiresInDays":null}""").body()["code"].asString()
        val otherResource = newResource(other)

        send("DELETE", "/api/admin/tenants/${tenant.id}", systemAdmin()).andExpect(status().isNoContent)

        send("GET", tenant.path, systemAdmin()).andExpectRejected(404, "NOT_FOUND")
        send("DELETE", "/api/admin/tenants/${tenant.id}", systemAdmin()).andExpectRejected(404, "NOT_FOUND")
        tryLogin(loginId, PASSWORD).andExpectRejected(401, "INVALID_CREDENTIALS")
        tryLogin(tenant.adminLoginId, PASSWORD).andExpectRejected(401, "INVALID_CREDENTIALS")
        send("GET", "/api/me", member).andExpectRejected(401, "UNAUTHENTICATED")
        send("GET", "/api/invitations/$code", null).andExpectRejected(404, "NOT_FOUND")
        // 다른 조직은 그대로다.
        send("GET", "${other.path}/resources", other.admin).andExpect(jsonPath("$[0].id").value(otherResource))
        send("GET", "${other.path}/members", other.admin).andExpect(jsonPath("$.length()").value(1))

        // 같은 ID로 조직을 다시 만들면 비어 있는 새 조직이다.
        send(
            "POST", "/api/admin/tenants", systemAdmin(),
            """{"id":"${tenant.id}","name":"다시 만든 조직","timezone":"Asia/Seoul",
               "admin":{"loginId":"${unique("adm")}","name":"관리자","email":"${unique("adm")}@example.com"}}""",
        ).andExpect(status().isCreated)
        send("GET", "${tenant.path}/resources?includeInactive=true", systemAdmin()).andExpect(jsonPath("$.length()").value(0))
        send("GET", "${tenant.path}/tags", systemAdmin()).andExpect(jsonPath("$.length()").value(0))
        send("GET", "${tenant.path}/members", systemAdmin()).andExpect(jsonPath("$.length()").value(1))
    }
}
