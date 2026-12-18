package io.github.coolcool.jabatda.api

import org.junit.jupiter.api.Test
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class AuthApiTest : ApiTestSupport() {
    @Test
    fun `로그인하지 않으면 401로 거절한다`() {
        send("GET", "/api/me", null).andExpectRejected(401, "UNAUTHENTICATED")
        send("GET", "/api/me", Session("not-a-token", null)).andExpectRejected(401, "UNAUTHENTICATED")
    }

    @Test
    fun `없는 ID와 틀린 비밀번호는 같은 응답으로 거절한다`() {
        val tenant = newTenant()
        val wrongPassword = tryLogin(tenant.adminLoginId, "Wrong-pass-1").andExpectRejected(401, "INVALID_CREDENTIALS").body()
        val unknownId = tryLogin("no-such-user", PASSWORD).andExpectRejected(401, "INVALID_CREDENTIALS").body()
        val malformedId = tryLogin("X", PASSWORD).andExpectRejected(401, "INVALID_CREDENTIALS").body()
        assertEquals(wrongPassword, unknownId)
        assertEquals(wrongPassword, malformedId)
    }

    @Test
    fun `로그인하면 접근 토큰을 본문으로, 갱신 토큰을 스크립트가 못 읽는 쿠키로 준다`() {
        val tenant = newTenant()
        val cookie = assertNotNull(tenant.admin.refreshCookie)
        assertTrue(cookie.isHttpOnly)
        assertEquals("/api", cookie.path)
        assertEquals("Strict", cookie.getAttribute("SameSite"))
        send("GET", "/api/me", tenant.admin)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.loginId").value(tenant.adminLoginId))
            .andExpect(jsonPath("$.role").value("ADMIN"))
            .andExpect(jsonPath("$.tenant.id").value(tenant.id))
            .andExpect(jsonPath("$.tenant.timezone").value("Asia/Seoul"))
            .andExpect(jsonPath("$.mustChangePassword").value(false))
    }

    @Test
    fun `전체 관리자는 조직과 구성원 번호가 없다`() {
        send("GET", "/api/me", systemAdmin())
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.role").value("SYSTEM_ADMIN"))
            .andExpect(jsonPath("$.tenant").isEmpty)
            .andExpect(jsonPath("$.memberId").isEmpty)
    }

    @Test
    fun `갱신 토큰은 한 번 쓰면 새것으로 바뀌고 쓴 것은 다시 쓸 수 없다`() {
        val session = newTenant().admin
        val refreshed = send("POST", "/api/auth/refresh", Session("expired-or-broken-token", session.refreshCookie))
            .andExpect(status().isOk).andReturn().response
        val newCookie = assertNotNull(refreshed.getCookie(REFRESH_COOKIE))
        assertNotEquals(session.refreshCookie?.value, newCookie.value)

        send("POST", "/api/auth/refresh", Session("", session.refreshCookie)).andExpectRejected(401, "UNAUTHENTICATED")
        send("POST", "/api/auth/refresh", Session("", newCookie)).andExpect(status().isOk)
    }

    @Test
    fun `갱신 토큰 쿠키가 없으면 갱신을 거절한다`() {
        send("POST", "/api/auth/refresh", null).andExpectRejected(401, "UNAUTHENTICATED")
    }

    @Test
    fun `로그아웃하면 그 갱신 토큰을 더는 쓸 수 없다`() {
        val session = newTenant().admin
        val response = send("POST", "/api/auth/logout", session).andExpect(status().isNoContent).andReturn().response
        assertEquals(0, assertNotNull(response.getCookie(REFRESH_COOKIE)).maxAge)
        send("POST", "/api/auth/refresh", session).andExpectRejected(401, "UNAUTHENTICATED")
    }

    @Test
    fun `비밀번호를 여섯 번 틀리면 잠기고 맞는 비밀번호로도 로그인할 수 없다`() {
        val tenant = newTenant()
        repeat(5) { tryLogin(tenant.adminLoginId, "Wrong-pass-1").andExpectRejected(401, "INVALID_CREDENTIALS") }
        tryLogin(tenant.adminLoginId, "Wrong-pass-1").andExpectRejected(423, "ACCOUNT_LOCKED")
        tryLogin(tenant.adminLoginId, PASSWORD).andExpectRejected(423, "ACCOUNT_LOCKED")
        // 잠기면 이미 로그인해 있던 곳의 갱신 토큰도 지워진다.
        send("POST", "/api/auth/refresh", tenant.admin).andExpectRejected(401, "UNAUTHENTICATED")
    }

    @Test
    fun `틀린 횟수는 맞게 로그인하면 0으로 돌아간다`() {
        val tenant = newTenant()
        repeat(5) { tryLogin(tenant.adminLoginId, "Wrong-pass-1").andExpectRejected(401, "INVALID_CREDENTIALS") }
        login(tenant.adminLoginId, PASSWORD)
        repeat(5) { tryLogin(tenant.adminLoginId, "Wrong-pass-1").andExpectRejected(401, "INVALID_CREDENTIALS") }
    }

    @Test
    fun `임시 비밀번호 상태에서는 새 비밀번호를 정하는 것 말고는 할 수 없다`() {
        val tenant = newTenant()
        val member = newMember(tenant)
        val temporaryPassword = send("POST", "${tenant.path}/members/${memberIdOf(member)}/password-reset", tenant.admin)
            .andExpect(status().isOk).body()["temporaryPassword"].asString()
        val loginId = send("GET", "/api/me", member).body()["loginId"].asString()

        // 초기화하면 이미 로그인해 있던 곳은 끊긴다.
        send("POST", "/api/auth/refresh", member).andExpectRejected(401, "UNAUTHENTICATED")

        val session = login(loginId, temporaryPassword)
        send("GET", "/api/me", session).andExpect(status().isOk).andExpect(jsonPath("$.mustChangePassword").value(true))
        send("GET", "/api/tenants", session).andExpectRejected(403, "PASSWORD_CHANGE_REQUIRED")
        send("GET", "${tenant.path}/resources", session).andExpectRejected(403, "PASSWORD_CHANGE_REQUIRED")
        send("POST", "/api/me/withdrawal", session, """{"password":"$temporaryPassword"}""")
            .andExpectRejected(403, "PASSWORD_CHANGE_REQUIRED")

        send(
            "POST", "/api/me/password", session,
            """{"currentPassword":"$temporaryPassword","newPassword":"New-passw0rd!"}""",
        ).andExpect(status().isNoContent)
        send("GET", "${tenant.path}/resources", session).andExpect(status().isOk)
    }

    @Test
    fun `비밀번호를 바꾸면 지금 로그인만 남고 다른 로그인은 끊긴다`() {
        val tenant = newTenant()
        val here = tenant.admin
        val elsewhere = login(tenant.adminLoginId, PASSWORD)

        send("POST", "/api/me/password", here, """{"currentPassword":"Wrong-pass-1","newPassword":"New-passw0rd!"}""")
            .andExpectRejected(401, "INVALID_CREDENTIALS")
        send("POST", "/api/me/password", here, """{"currentPassword":"$PASSWORD","newPassword":"short"}""")
            .andExpectRejected(422, "INVALID_INPUT")
        send("POST", "/api/me/password", here, """{"currentPassword":"$PASSWORD","newPassword":"New-passw0rd!"}""")
            .andExpect(status().isNoContent)

        send("POST", "/api/auth/refresh", elsewhere).andExpectRejected(401, "UNAUTHENTICATED")
        send("POST", "/api/auth/refresh", here).andExpect(status().isOk)
        tryLogin(tenant.adminLoginId, PASSWORD).andExpectRejected(401, "INVALID_CREDENTIALS")
        login(tenant.adminLoginId, "New-passw0rd!")
    }

    @Test
    fun `일반 사용자만 탈퇴할 수 있고 탈퇴하면 로그인할 수 없다`() {
        val tenant = newTenant()
        val loginId = unique("usr")
        val member = newMember(tenant, loginId)

        send("POST", "/api/me/withdrawal", tenant.admin, """{"password":"$PASSWORD"}""").andExpectRejected(403, "FORBIDDEN")
        send("POST", "/api/me/withdrawal", member, """{"password":"Wrong-pass-1"}""")
            .andExpectRejected(401, "INVALID_CREDENTIALS")
        send("POST", "/api/me/withdrawal", member, """{"password":"$PASSWORD"}""").andExpect(status().isNoContent)

        tryLogin(loginId, PASSWORD).andExpectRejected(401, "INVALID_CREDENTIALS")
        // 접근 토큰은 아직 만료 전이지만 계정이 없으므로 로그인하지 않은 것으로 본다.
        send("GET", "/api/me", member).andExpectRejected(401, "UNAUTHENTICATED")
    }

    @Test
    fun `열어 두지 않은 주소는 없다고 답한다`() {
        send("GET", "/api/auth/unknown", null).andExpect(status().isNotFound)
        send("GET", "/api/no-such-thing", systemAdmin()).andExpectRejected(404, "NOT_FOUND")
    }
}
