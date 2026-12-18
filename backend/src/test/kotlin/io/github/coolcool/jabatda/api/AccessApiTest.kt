package io.github.coolcool.jabatda.api

import org.junit.jupiter.api.Test
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

/** 누가 어디까지 볼 수 있고 할 수 있는가. */
class AccessApiTest : ApiTestSupport() {
    @Test
    fun `다른 조직은 없는 조직과 똑같이 404로 답한다`() {
        val mine = newTenant()
        val other = newTenant()
        val otherResource = newResource(other)

        send("GET", other.path, mine.admin).andExpectRejected(404, "NOT_FOUND")
        send("GET", "${other.path}/resources", mine.admin).andExpectRejected(404, "NOT_FOUND")
        send("GET", "${other.path}/members", mine.admin).andExpectRejected(404, "NOT_FOUND")
        send("DELETE", "${other.path}/resources/$otherResource", mine.admin).andExpectRejected(404, "NOT_FOUND")
        send("GET", "/api/tenants/no-such-org/resources", mine.admin).andExpectRejected(404, "NOT_FOUND")
        send("GET", "/api/tenants/Bad Id!/resources", mine.admin).andExpectRejected(404, "NOT_FOUND")
    }

    @Test
    fun `자기 조직의 주소로 다른 조직의 것을 건드릴 수 없다`() {
        val mine = newTenant()
        val other = newTenant()
        val otherResource = newResource(other)
        val otherMember = memberIdOf(newMember(other))
        val otherTag = send("POST", "${other.path}/tags", other.admin, """{"target":"RESOURCE","name":"층"}""")
            .body()["id"].asLong()

        send("DELETE", "${mine.path}/resources/$otherResource", mine.admin).andExpectRejected(404, "NOT_FOUND")
        send("GET", "${mine.path}/resources/$otherResource/reservation-count", mine.admin).andExpectRejected(404, "NOT_FOUND")
        send("DELETE", "${mine.path}/members/$otherMember", mine.admin).andExpectRejected(404, "NOT_FOUND")
        send("DELETE", "${mine.path}/tags/$otherTag", mine.admin).andExpectRejected(404, "NOT_FOUND")
        // 다른 조직의 태그는 붙일 수 없다.
        send("POST", "${mine.path}/resources", mine.admin, resourceBody("회의실", listOf(otherTag)))
            .andExpectRejected(400, "BAD_REQUEST")
    }

    @Test
    fun `조직 목록은 전체 관리자에게 전부를, 구성원에게 자기 조직만 준다`() {
        val mine = newTenant()
        val other = newTenant()

        send("GET", "/api/tenants", mine.admin)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].id").value(mine.id))
        send("GET", "/api/tenants", systemAdmin())
            .andExpect(jsonPath("$[?(@.id == '${mine.id}')]").exists())
            .andExpect(jsonPath("$[?(@.id == '${other.id}')]").exists())
        send("GET", other.path, systemAdmin()).andExpect(status().isOk).andExpect(jsonPath("$.id").value(other.id))
    }

    @Test
    fun `일반 사용자는 관리 기능을 쓸 수 없다`() {
        val tenant = newTenant()
        val member = newMember(tenant)
        val resource = newResource(tenant)
        val rule = """{"rule":{"unitMinutes":60,"opensAt":"00:00","closesAt":"00:00"}}"""

        send("GET", tenant.path, member).andExpect(status().isOk)
        send("GET", "${tenant.path}/resources", member).andExpect(status().isOk)
        send("GET", "${tenant.path}/tags", member).andExpect(status().isOk)

        send("PUT", tenant.path, member, """{"name":"새 이름"}""").andExpectRejected(403, "FORBIDDEN")
        send("GET", "${tenant.path}/resources?includeInactive=true", member).andExpectRejected(403, "FORBIDDEN")
        send("POST", "${tenant.path}/resources", member, resourceBody("회의실")).andExpectRejected(403, "FORBIDDEN")
        send("PUT", "${tenant.path}/resources/$resource", member, resourceBody("회의실")).andExpectRejected(403, "FORBIDDEN")
        send("PUT", "${tenant.path}/resources/$resource/active", member, """{"isActive":false}""")
            .andExpectRejected(403, "FORBIDDEN")
        send("DELETE", "${tenant.path}/resources/$resource", member).andExpectRejected(403, "FORBIDDEN")
        send("PUT", "${tenant.path}/resources/order", member, """{"resourceIds":[$resource]}""")
            .andExpectRejected(403, "FORBIDDEN")
        send("POST", "${tenant.path}/resources/$resource/rule-preview", member, rule).andExpectRejected(403, "FORBIDDEN")
        send("GET", "${tenant.path}/resources/$resource/reservation-count", member).andExpectRejected(403, "FORBIDDEN")
        send("POST", "${tenant.path}/tags", member, """{"target":"RESOURCE","name":"층"}""").andExpectRejected(403, "FORBIDDEN")
        send("GET", "${tenant.path}/members", member).andExpectRejected(403, "FORBIDDEN")
        send("GET", "${tenant.path}/invitations", member).andExpectRejected(403, "FORBIDDEN")
        send("POST", "${tenant.path}/invitations", member, """{"expiresInDays":null}""").andExpectRejected(403, "FORBIDDEN")
    }

    @Test
    fun `전체 관리자 기능은 전체 관리자만 쓴다`() {
        val tenant = newTenant()
        val newAdmin = """{"loginId":"${unique("sys")}","name":"새 관리자","email":"${unique("sys")}@example.com"}"""

        send("GET", "/api/admin/admins", tenant.admin).andExpectRejected(403, "FORBIDDEN")
        send("POST", "/api/admin/admins", tenant.admin, newAdmin).andExpectRejected(403, "FORBIDDEN")
        send("GET", "/api/admin/tenant-invitations", tenant.admin).andExpectRejected(403, "FORBIDDEN")
        send("POST", "/api/admin/tenant-invitations", tenant.admin, """{"expiresInDays":1}""")
            .andExpectRejected(403, "FORBIDDEN")
        send("DELETE", "/api/admin/tenants/${tenant.id}", tenant.admin).andExpectRejected(403, "FORBIDDEN")
        send(
            "POST", "/api/admin/tenants", tenant.admin,
            """{"id":"${unique("org")}","name":"조직","timezone":"Asia/Seoul","admin":$newAdmin}""",
        ).andExpectRejected(403, "FORBIDDEN")
    }

    @Test
    fun `전체 관리자는 어느 조직이든 관리하지만 예약은 할 수 없다`() {
        val tenant = newTenant()
        val admin = systemAdmin()
        val resource = send("POST", "${tenant.path}/resources", admin, resourceBody("전체 관리자가 만든 자원"))
            .andExpect(status().isCreated).body()["id"].asLong()

        send("GET", "${tenant.path}/members", admin).andExpect(status().isOk)
        reserve(tenant, admin, resource, seoul(1, "10:00"), seoul(1, "11:00")).andExpectRejected(403, "FORBIDDEN")
        send("GET", "${tenant.path}/my-reservations", admin).andExpectRejected(403, "FORBIDDEN")
    }
}
