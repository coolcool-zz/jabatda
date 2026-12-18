package io.github.coolcool.jabatda.api

import org.junit.jupiter.api.Test
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import java.util.concurrent.Callable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals

/**
 * 사전 조회만으로는 지켜지지 않는 규칙이 동시 요청에서도 지켜지는지 확인한다.
 * 요청들을 한꺼번에 출발시켜 응답의 상태 코드를 모은다.
 */
class ConcurrencyApiTest : ApiTestSupport() {
    private fun <T> together(inputs: List<T>, request: (T) -> Int): List<Int> {
        val pool = Executors.newFixedThreadPool(inputs.size)
        val ready = CountDownLatch(inputs.size)
        val start = CountDownLatch(1)
        try {
            val futures = inputs.map { input ->
                pool.submit(
                    Callable {
                        ready.countDown()
                        start.await()
                        request(input)
                    },
                )
            }
            ready.await(10, TimeUnit.SECONDS)
            start.countDown()
            return futures.map { it.get(60, TimeUnit.SECONDS) }
        } finally {
            pool.shutdownNow()
        }
    }

    @Test
    fun `같은 자원의 같은 시간에 동시에 예약하면 하나만 성공한다`() {
        val tenant = newTenant()
        val resource = newResource(tenant)
        val members = (1..8).map { newMember(tenant) }

        val statuses = together(members) { member ->
            reserve(tenant, member, resource, seoul(1, "10:00"), seoul(1, "11:00")).andReturn().response.status
        }

        assertEquals(1, statuses.count { it == 201 }, "응답: $statuses")
        assertEquals(7, statuses.count { it == 409 }, "응답: $statuses")
        send("GET", "${tenant.path}/resources/$resource/reservation-count", tenant.admin)
            .andExpect(jsonPath("$.count").value(1))
    }

    @Test
    fun `겹치는 시간에 동시에 예약해도 겹친 채로 저장되지 않는다`() {
        val tenant = newTenant()
        val resource = newResource(tenant)
        val member = newMember(tenant)
        // 30분씩 어긋난 한 시간짜리 예약 여섯 개. 서로 이웃한 것끼리 겹친다.
        val starts = listOf("10:00", "10:30", "11:00", "11:30", "12:00", "12:30")

        val statuses = together(starts) { start ->
            val from = seoul(1, start)
            reserve(tenant, member, resource, from, from.plusSeconds(3600)).andReturn().response.status
        }

        val accepted = send("GET", "${tenant.path}/my-reservations", member).items()
            .map { it["start"].asString() to it["end"].asString() }
        assertEquals(statuses.count { it == 201 }, accepted.size, "응답: $statuses")
        accepted.zipWithNext().forEach { (earlier, later) ->
            assert(earlier.second <= later.first) { "겹친 예약이 저장되었다: $earlier, $later" }
        }
    }

    @Test
    fun `자원을 비활성으로 바꾸는 것과 예약이 동시에 들어와도 비활성 자원에 예약이 남지 않는다`() {
        val tenant = newTenant()
        val resource = newResource(tenant)
        val member = newMember(tenant)
        val requests = listOf("deactivate", "10:00", "11:00", "12:00", "13:00")

        together(requests) { request ->
            if (request == "deactivate") {
                send("PUT", "${tenant.path}/resources/$resource/active", tenant.admin, """{"isActive":false}""")
                    .andReturn().response.status
            } else {
                val from = seoul(1, request)
                reserve(tenant, member, resource, from, from.plusSeconds(3600)).andReturn().response.status
            }
        }

        send("GET", "${tenant.path}/resources/$resource/reservation-count", tenant.admin)
            .andExpect(jsonPath("$.count").value(0))
    }

    @Test
    fun `조직 생성 초대 링크를 동시에 수락해도 조직은 하나만 만들어진다`() {
        val code = send("POST", "/api/admin/tenant-invitations", systemAdmin(), """{"expiresInDays":null}""")
            .body()["code"].asString()
        val tenantIds = (1..4).map { unique("org") }

        val statuses = together(tenantIds) { tenantId ->
            val body = signupBody(unique("own"), ""","tenantId":"$tenantId","tenantName":"조직","timezone":"Asia/Seoul"""")
            send("POST", "/api/invitations/$code/accept", null, body).andReturn().response.status
        }

        assertEquals(1, statuses.count { it == 204 }, "응답: $statuses")
        val created = tenantIds.count { send("GET", "/api/tenants/$it", systemAdmin()).andReturn().response.status == 200 }
        assertEquals(1, created)
    }

    @Test
    fun `같은 ID로 동시에 가입해도 계정은 하나만 만들어진다`() {
        val tenant = newTenant()
        val codes = (1..4).map {
            send("POST", "${tenant.path}/invitations", tenant.admin, """{"expiresInDays":1}""").body()["code"].asString()
        }
        val loginId = unique("usr")

        val statuses = together(codes) { code ->
            val body = """{"loginId":"$loginId","name":"이름","password":"$PASSWORD","email":"${unique("mail")}@example.com"}"""
            send("POST", "/api/invitations/$code/accept", null, body).andReturn().response.status
        }

        assertEquals(1, statuses.count { it == 204 }, "응답: $statuses")
        assertEquals(3, statuses.count { it == 409 }, "응답: $statuses")
        send("GET", "${tenant.path}/members", tenant.admin).andExpect(jsonPath("$.length()").value(2))
    }

    @Test
    fun `두 관리자가 동시에 서로의 관리자 역할을 빼도 관리자가 한 명은 남는다`() {
        val tenant = newTenant()
        val second = newMember(tenant)
        val firstId = memberIdOf(tenant.admin)
        val secondId = memberIdOf(second)
        send("PUT", "${tenant.path}/members/$secondId/role", tenant.admin, """{"role":"ADMIN"}""")

        val statuses = together(listOf(tenant.admin to secondId, second to firstId)) { (by, target) ->
            send("PUT", "${tenant.path}/members/$target/role", by, """{"role":"MEMBER"}""").andReturn().response.status
        }

        val admins = send("GET", "${tenant.path}/members", systemAdmin()).items().count { it["role"].asString() == "ADMIN" }
        assertEquals(1, admins, "응답: $statuses")
    }
}
