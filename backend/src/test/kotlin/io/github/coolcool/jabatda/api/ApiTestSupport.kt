package io.github.coolcool.jabatda.api

import jakarta.servlet.http.Cookie
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicInteger

/** 로그인한 상태. 접근 토큰은 헤더로, 갱신 토큰은 쿠키로 보낸다. */
class Session(val accessToken: String, val refreshCookie: Cookie?)

/**
 * API 테스트의 공통 도구. 서버 전체를 띄우고 실제 요청을 보내 응답을 확인한다.
 *
 * 테스트들은 DB를 함께 쓴다. 서로 영향을 주지 않도록 테스트마다 [newTenant]로 새 조직을 만들어 그 안에서만 움직인다.
 */
@SpringBootTest
@AutoConfigureMockMvc
abstract class ApiTestSupport {
    @Autowired
    protected lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var jsonMapper: JsonMapper

    @Value("\${jabatda.auth.initial-admin-password}")
    private lateinit var initialAdminPassword: String

    /** 조직 하나와 그 조직의 관리자 한 명. */
    class TenantFixture(val id: String, val admin: Session, val adminLoginId: String) {
        val path = "/api/tenants/$id"
    }

    protected fun systemAdmin(): Session = login(INITIAL_ADMIN, initialAdminPassword)

    /** 전체 관리자가 조직을 만들고, 첫 관리자가 임시 비밀번호를 바꾼 상태까지 간다. */
    protected fun newTenant(): TenantFixture {
        val id = unique("org")
        val adminLoginId = unique("adm")
        val temporaryPassword = send(
            "POST", "/api/admin/tenants", systemAdmin(),
            """{"id":"$id","name":"조직 $id","timezone":"Asia/Seoul",
               "admin":{"loginId":"$adminLoginId","name":"관리자","email":"$adminLoginId@example.com"}}""",
        ).andExpect(status().isCreated).body()["temporaryPassword"].asString()
        val first = login(adminLoginId, temporaryPassword)
        send(
            "POST", "/api/me/password", first,
            """{"currentPassword":"$temporaryPassword","newPassword":"$PASSWORD"}""",
        ).andExpect(status().isNoContent)
        return TenantFixture(id, login(adminLoginId, PASSWORD), adminLoginId)
    }

    /** 구성원 초대 링크로 일반 사용자 한 명을 가입시키고 로그인한다. */
    protected fun newMember(tenant: TenantFixture, loginId: String = unique("usr")): Session {
        val code = send("POST", "${tenant.path}/invitations", tenant.admin, """{"expiresInDays":7}""")
            .andExpect(status().isCreated).body()["code"].asString()
        send("POST", "/api/invitations/$code/accept", null, signupBody(loginId)).andExpect(status().isNoContent)
        return login(loginId, PASSWORD)
    }

    protected fun signupBody(loginId: String, extra: String = ""): String =
        """{"loginId":"$loginId","name":"이름 $loginId","password":"$PASSWORD","email":"$loginId@example.com"$extra}"""

    protected fun login(loginId: String, password: String): Session {
        val result = tryLogin(loginId, password).andExpect(status().isOk).andReturn()
        val accessToken = jsonMapper.readTree(result.response.contentAsString)["accessToken"].asString()
        return Session(accessToken, result.response.getCookie(REFRESH_COOKIE))
    }

    protected fun tryLogin(loginId: String, password: String): ResultActions =
        send("POST", "/api/auth/login", null, """{"loginId":"$loginId","password":"$password"}""")

    protected fun memberIdOf(session: Session): Long = send("GET", "/api/me", session).body()["memberId"].asLong()

    protected fun send(method: String, path: String, session: Session?, body: String? = null): ResultActions {
        val request: MockHttpServletRequestBuilder = when (method) {
            "GET" -> MockMvcRequestBuilders.get(path)
            "POST" -> MockMvcRequestBuilders.post(path)
            "PUT" -> MockMvcRequestBuilders.put(path)
            "DELETE" -> MockMvcRequestBuilders.delete(path)
            else -> error("쓰지 않는 메서드: $method")
        }
        if (session != null) {
            request.header("Authorization", "Bearer ${session.accessToken}")
            session.refreshCookie?.let { request.cookie(it) }
        }
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body)
        }
        return mockMvc.perform(request)
    }

    protected fun ResultActions.body(): JsonNode = jsonMapper.readTree(andReturn().response.contentAsString)

    /** 배열로 온 응답의 항목들. */
    protected fun ResultActions.items(): List<JsonNode> = body().let { array -> (0 until array.size()).map { array[it] } }

    /** 거절 응답의 상태 코드와 `code`를 확인한다. */
    protected fun ResultActions.andExpectRejected(httpStatus: Int, code: String): ResultActions =
        andExpect(status().`is`(httpStatus)).andExpect(jsonPath("$.code").value(code))

    /** 자원을 하나 만들고 ID를 돌려준다. 예약 설정은 30분 단위, 하루 종일이다. */
    protected fun newResource(tenant: TenantFixture, name: String = "회의실", tagIds: List<Long> = emptyList()): Long =
        send("POST", "${tenant.path}/resources", tenant.admin, resourceBody(name, tagIds))
            .andExpect(status().isCreated).body()["id"].asLong()

    protected fun resourceBody(
        name: String,
        tagIds: List<Long> = emptyList(),
        rule: String = """{"unitMinutes":30,"opensAt":"00:00","closesAt":"00:00"}""",
    ): String = """{"name":"$name","description":"","tagIds":$tagIds,"rule":$rule}"""

    protected fun reserve(tenant: TenantFixture, session: Session, resourceId: Long, start: Instant, end: Instant) =
        send(
            "POST", "${tenant.path}/reservations", session,
            """{"resourceId":$resourceId,"start":"$start","end":"$end","memo":""}""",
        )

    /** 오늘부터 [daysFromToday]일 뒤 [time](한국 시간)의 시각. */
    protected fun seoul(daysFromToday: Long, time: String): Instant =
        LocalDate.now(SEOUL).plusDays(daysFromToday).atTime(LocalTime.parse(time)).atZone(SEOUL).toInstant()

    protected fun unique(prefix: String): String = "$prefix-${SEQUENCE.incrementAndGet()}-${System.nanoTime() % 100000}"

    companion object {
        const val INITIAL_ADMIN = "jabatda_admin"
        const val PASSWORD = "Passw0rd!test"
        const val REFRESH_COOKIE = "jabatda_refresh"
        val SEOUL: ZoneId = ZoneId.of("Asia/Seoul")
        private val SEQUENCE = AtomicInteger()
    }
}
