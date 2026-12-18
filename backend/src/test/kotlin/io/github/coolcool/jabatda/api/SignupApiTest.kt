package io.github.coolcool.jabatda.api

import org.junit.jupiter.api.Test
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

/** 초대 링크 만들기와 초대 링크로 가입하기. */
class SignupApiTest : ApiTestSupport() {
    private fun memberInvitation(tenant: TenantFixture, body: String = """{"expiresInDays":7}"""): String =
        send("POST", "${tenant.path}/invitations", tenant.admin, body)
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.status").value("USABLE"))
            .body()["code"].asString()

    private fun tenantInvitation(): String =
        send("POST", "/api/admin/tenant-invitations", systemAdmin(), """{"expiresInDays":null}""")
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.expiresAt").isEmpty)
            .body()["code"].asString()

    @Test
    fun `구성원 초대 링크로 가입하면 그 조직의 일반 사용자가 된다`() {
        val tenant = newTenant()
        val code = memberInvitation(tenant)
        val loginId = unique("usr")

        send("GET", "/api/invitations/$code", null)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.kind").value("MEMBER"))
            .andExpect(jsonPath("$.tenantName").value("조직 ${tenant.id}"))
        send("POST", "/api/invitations/$code/accept", null, signupBody(loginId)).andExpect(status().isNoContent)

        send("GET", "/api/me", login(loginId, PASSWORD))
            .andExpect(jsonPath("$.role").value("MEMBER"))
            .andExpect(jsonPath("$.tenant.id").value(tenant.id))
        // 구성원 초대 링크는 여러 번 쓸 수 있다.
        send("POST", "/api/invitations/$code/accept", null, signupBody(unique("usr"))).andExpect(status().isNoContent)
    }

    @Test
    fun `가입할 때 입력이 규칙에 맞지 않거나 이미 쓰이는 값이면 거절한다`() {
        val tenant = newTenant()
        val code = memberInvitation(tenant)
        val taken = unique("usr")
        send("POST", "/api/invitations/$code/accept", null, signupBody(taken)).andExpect(status().isNoContent)

        send("POST", "/api/invitations/$code/accept", null, signupBody(taken)).andExpectRejected(409, "LOGIN_ID_TAKEN")
        send(
            "POST", "/api/invitations/$code/accept", null,
            """{"loginId":"${unique("usr")}","name":"이름","password":"$PASSWORD","email":"$taken@example.com"}""",
        ).andExpectRejected(409, "EMAIL_TAKEN")
        send("POST", "/api/invitations/$code/accept", null, signupBody("Bad Id")).andExpectRejected(422, "INVALID_INPUT")
        send(
            "POST", "/api/invitations/$code/accept", null,
            """{"loginId":"${unique("usr")}","name":"이름","password":"onlyletters","email":"a@example.com"}""",
        ).andExpectRejected(422, "INVALID_INPUT")
        send(
            "POST", "/api/invitations/$code/accept", null,
            """{"loginId":"${unique("usr")}","name":"이름","password":"$PASSWORD","email":"not-an-email"}""",
        ).andExpectRejected(422, "INVALID_INPUT")
        send("POST", "/api/invitations/$code/accept", null, """{"loginId":"abcd"}""").andExpectRejected(400, "BAD_REQUEST")
    }

    @Test
    fun `폐기했거나 없는 초대 링크는 구분하지 않고 404로 답한다`() {
        val tenant = newTenant()
        val code = memberInvitation(tenant)

        send("DELETE", "${tenant.path}/invitations/$code", tenant.admin)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.status").value("REVOKED"))
        send("GET", "/api/invitations/$code", null).andExpectRejected(404, "NOT_FOUND")
        send("POST", "/api/invitations/$code/accept", null, signupBody(unique("usr"))).andExpectRejected(404, "NOT_FOUND")
        send("GET", "/api/invitations/no-such-code", null).andExpectRejected(404, "NOT_FOUND")
        send("GET", "${tenant.path}/invitations", tenant.admin)
            .andExpect(jsonPath("$[?(@.code == '$code')].status").value("REVOKED"))
    }

    @Test
    fun `다른 조직의 초대 링크는 폐기할 수 없다`() {
        val mine = newTenant()
        val other = newTenant()
        val code = memberInvitation(other)
        val tenantCode = tenantInvitation()

        send("DELETE", "${mine.path}/invitations/$code", mine.admin).andExpectRejected(404, "NOT_FOUND")
        send("DELETE", "${mine.path}/invitations/$tenantCode", mine.admin).andExpectRejected(404, "NOT_FOUND")
        send("GET", "/api/invitations/$code", null).andExpect(status().isOk)
    }

    @Test
    fun `초대 링크의 유효 기간은 1일에서 365일 사이다`() {
        val tenant = newTenant()
        send("POST", "${tenant.path}/invitations", tenant.admin, """{"expiresInDays":0}""").andExpectRejected(422, "INVALID_INPUT")
        send("POST", "${tenant.path}/invitations", tenant.admin, """{"expiresInDays":366}""").andExpectRejected(422, "INVALID_INPUT")
        send("POST", "${tenant.path}/invitations", tenant.admin, """{"expiresInDays":365}""")
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.expiresAt").isNotEmpty)
    }

    @Test
    fun `조직 생성 초대 링크로 가입하면 새 조직의 관리자가 되고 링크는 한 번만 쓸 수 있다`() {
        val code = tenantInvitation()
        val tenantId = unique("org")
        val loginId = unique("own")
        val newTenant = ""","tenantId":"$tenantId","tenantName":"새 조직","timezone":"Europe/Paris""""

        send("GET", "/api/invitations/$code", null)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.kind").value("TENANT_CREATION"))
            .andExpect(jsonPath("$.tenantName").isEmpty)
        // 조직 정보 없이는 수락할 수 없다.
        send("POST", "/api/invitations/$code/accept", null, signupBody(unique("own"))).andExpectRejected(422, "INVALID_VALUE")
        send(
            "POST", "/api/invitations/$code/accept", null,
            signupBody(unique("own"), ""","tenantId":"$tenantId","tenantName":"새 조직","timezone":"Mars/Base""""),
        ).andExpectRejected(422, "INVALID_TIMEZONE")
        send("POST", "/api/invitations/$code/accept", null, signupBody(loginId, newTenant)).andExpect(status().isNoContent)

        send("GET", "/api/me", login(loginId, PASSWORD))
            .andExpect(jsonPath("$.role").value("ADMIN"))
            .andExpect(jsonPath("$.tenant.id").value(tenantId))
            .andExpect(jsonPath("$.tenant.timezone").value("Europe/Paris"))

        send("GET", "/api/invitations/$code", null).andExpectRejected(404, "NOT_FOUND")
        send("POST", "/api/invitations/$code/accept", null, signupBody(unique("own"), newTenant))
            .andExpectRejected(409, "INVITATION_USED")
        send("GET", "/api/admin/tenant-invitations", systemAdmin())
            .andExpect(jsonPath("$[?(@.code == '$code')].status").value("USED"))
    }

    @Test
    fun `이미 있는 조직 ID로는 조직을 만들 수 없고 초대 링크는 그대로 남는다`() {
        val existing = newTenant()
        val code = tenantInvitation()
        val loginId = unique("own")
        val body = signupBody(loginId, ""","tenantId":"${existing.id}","tenantName":"겹침","timezone":"Asia/Seoul"""")

        send("POST", "/api/invitations/$code/accept", null, body).andExpectRejected(409, "TENANT_ID_TAKEN")
        // 실패하면 계정도 만들어지지 않는다.
        tryLogin(loginId, PASSWORD).andExpectRejected(401, "INVALID_CREDENTIALS")
        send("GET", "/api/invitations/$code", null).andExpect(status().isOk)
    }
}
