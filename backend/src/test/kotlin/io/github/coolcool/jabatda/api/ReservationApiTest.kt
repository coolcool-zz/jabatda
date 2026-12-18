package io.github.coolcool.jabatda.api

import org.junit.jupiter.api.Test
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

class ReservationApiTest : ApiTestSupport() {
    @Test
    fun `예약하면 자원 이름과 예약한 사람 이름이 함께 온다`() {
        val tenant = newTenant()
        val loginId = unique("usr")
        val member = newMember(tenant, loginId)
        val resource = newResource(tenant, "대회의실")

        send(
            "POST", "${tenant.path}/reservations", member,
            """{"resourceId":$resource,"start":"${seoul(1, "10:00")}","end":"${seoul(1, "11:30")}","memo":" 주간 회의 "}""",
        )
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.resourceId").value(resource))
            .andExpect(jsonPath("$.resourceName").value("대회의실"))
            .andExpect(jsonPath("$.memberId").value(memberIdOf(member)))
            .andExpect(jsonPath("$.memberName").value("이름 $loginId"))
            .andExpect(jsonPath("$.start").value(seoul(1, "10:00").toString()))
            .andExpect(jsonPath("$.end").value(seoul(1, "11:30").toString()))
            .andExpect(jsonPath("$.memo").value("주간 회의"))
            .andExpect(jsonPath("$.canCancel").value(true))
    }

    @Test
    fun `같은 자원에 시간이 겹치면 거절하고 맞닿은 시간은 받는다`() {
        val tenant = newTenant()
        val first = newMember(tenant)
        val second = newMember(tenant)
        val resource = newResource(tenant)
        val other = newResource(tenant, "다른 자원")
        reserve(tenant, first, resource, seoul(1, "10:00"), seoul(1, "11:00")).andExpect(status().isCreated)

        reserve(tenant, second, resource, seoul(1, "10:00"), seoul(1, "11:00")).andExpectRejected(409, "RESERVATION_CONFLICT")
        reserve(tenant, second, resource, seoul(1, "10:30"), seoul(1, "11:30")).andExpectRejected(409, "RESERVATION_CONFLICT")
        reserve(tenant, second, resource, seoul(1, "09:00"), seoul(1, "12:00")).andExpectRejected(409, "RESERVATION_CONFLICT")
        reserve(tenant, second, resource, seoul(1, "09:00"), seoul(1, "10:00")).andExpect(status().isCreated)
        reserve(tenant, second, resource, seoul(1, "11:00"), seoul(1, "12:00")).andExpect(status().isCreated)
        // 다른 자원의 같은 시간은 겹치지 않는다.
        reserve(tenant, second, other, seoul(1, "10:00"), seoul(1, "11:00")).andExpect(status().isCreated)
    }

    @Test
    fun `예약 시간은 자원의 예약 단위와 예약 가능 시간에 맞아야 한다`() {
        val tenant = newTenant()
        val member = newMember(tenant)
        val resource = send(
            "POST", "${tenant.path}/resources", tenant.admin,
            resourceBody("업무 시간 회의실", rule = """{"unitMinutes":60,"opensAt":"09:00","closesAt":"18:00"}"""),
        ).body()["id"].asLong()

        reserve(tenant, member, resource, seoul(1, "09:30"), seoul(1, "10:30")).andExpectRejected(422, "TIME_NOT_ACCEPTED")
        reserve(tenant, member, resource, seoul(1, "10:00"), seoul(1, "10:30")).andExpectRejected(422, "TIME_NOT_ACCEPTED")
        reserve(tenant, member, resource, seoul(1, "08:00"), seoul(1, "09:00")).andExpectRejected(422, "TIME_NOT_ACCEPTED")
        reserve(tenant, member, resource, seoul(1, "17:00"), seoul(1, "19:00")).andExpectRejected(422, "TIME_NOT_ACCEPTED")
        reserve(tenant, member, resource, seoul(1, "11:00"), seoul(1, "10:00")).andExpectRejected(422, "INVALID_VALUE")
        reserve(tenant, member, resource, seoul(1, "09:00"), seoul(1, "10:00")).andExpect(status().isCreated)
        reserve(tenant, member, resource, seoul(1, "16:00"), seoul(1, "18:00")).andExpect(status().isCreated)
    }

    @Test
    fun `예약 요청의 형식이 틀리면 거절한다`() {
        val tenant = newTenant()
        val member = newMember(tenant)
        val resource = newResource(tenant)
        fun post(body: String) = send("POST", "${tenant.path}/reservations", member, body)
        val start = seoul(1, "10:00")
        val end = seoul(1, "11:00")

        post("""{"resourceId":$resource,"start":"내일","end":"$end","memo":""}""").andExpectRejected(400, "BAD_REQUEST")
        post("""{"resourceId":$resource,"start":"$start"}""").andExpectRejected(400, "BAD_REQUEST")
        post("""{"resourceId":$resource,"start":"$start","end":"$end","memo":"${"가".repeat(101)}"}""")
            .andExpectRejected(422, "INVALID_INPUT")
        post("""{"resourceId":999999,"start":"$start","end":"$end","memo":""}""").andExpectRejected(404, "NOT_FOUND")
        send("GET", "${tenant.path}/reservations", member).andExpectRejected(400, "BAD_REQUEST")
        send("GET", "${tenant.path}/reservations?from=어제&to=$end", member).andExpectRejected(400, "BAD_REQUEST")
    }

    @Test
    fun `예약 조회는 구간과 겹치는 예약만 시작 시각 순으로 준다`() {
        val tenant = newTenant()
        val member = newMember(tenant)
        val resource = newResource(tenant)
        reserve(tenant, member, resource, seoul(1, "12:00"), seoul(1, "13:00")).andExpect(status().isCreated)
        reserve(tenant, member, resource, seoul(1, "09:00"), seoul(1, "10:00")).andExpect(status().isCreated)
        fun list(from: String, to: String) =
            send("GET", "${tenant.path}/reservations?from=${seoul(1, from)}&to=${seoul(1, to)}", member)

        list("00:00", "23:30")
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].start").value(seoul(1, "09:00").toString()))
            .andExpect(jsonPath("$[1].start").value(seoul(1, "12:00").toString()))
        // 구간의 시작에 딱 끝나는 예약과 구간의 끝에 딱 시작하는 예약은 들어가지 않는다.
        list("10:00", "12:00").andExpect(jsonPath("$.length()").value(0))
        list("09:30", "12:30").andExpect(jsonPath("$.length()").value(2))
        list("09:59", "10:01").andExpect(jsonPath("$.length()").value(1))
    }

    @Test
    fun `일반 사용자는 시작 전인 자기 예약만 취소할 수 있고 관리자는 모두 취소할 수 있다`() {
        val tenant = newTenant()
        val owner = newMember(tenant)
        val stranger = newMember(tenant)
        val resource = newResource(tenant)
        val upcoming = reserve(tenant, owner, resource, seoul(1, "10:00"), seoul(1, "11:00")).body()["id"].asLong()
        val started = reserve(tenant, owner, resource, seoul(-1, "10:00"), seoul(-1, "11:00")).body()["id"].asLong()
        val range = "from=${seoul(-2, "00:00")}&to=${seoul(2, "00:00")}"

        send("GET", "${tenant.path}/reservations?$range", owner)
            .andExpect(jsonPath("$[?(@.id == $upcoming)].canCancel").value(true))
            .andExpect(jsonPath("$[?(@.id == $started)].canCancel").value(false))
        send("GET", "${tenant.path}/reservations?$range", stranger)
            .andExpect(jsonPath("$[?(@.id == $upcoming)].canCancel").value(false))
        send("GET", "${tenant.path}/reservations?$range", tenant.admin)
            .andExpect(jsonPath("$[?(@.id == $started)].canCancel").value(true))

        send("DELETE", "${tenant.path}/reservations/$upcoming", stranger).andExpectRejected(403, "FORBIDDEN")
        send("DELETE", "${tenant.path}/reservations/$started", owner).andExpectRejected(409, "ALREADY_STARTED")
        send("DELETE", "${tenant.path}/reservations/$upcoming", owner).andExpect(status().isNoContent)
        send("DELETE", "${tenant.path}/reservations/$upcoming", owner).andExpectRejected(404, "NOT_FOUND")
        send("DELETE", "${tenant.path}/reservations/$started", tenant.admin).andExpect(status().isNoContent)
        send("DELETE", "${tenant.path}/reservations/$started", systemAdmin()).andExpectRejected(404, "NOT_FOUND")
    }

    @Test
    fun `내 예약은 내가 한 예약만 지난 것까지 시작 시각 순으로 준다`() {
        val tenant = newTenant()
        val me = newMember(tenant)
        val someone = newMember(tenant)
        val resource = newResource(tenant)
        reserve(tenant, me, resource, seoul(3, "10:00"), seoul(3, "11:00")).andExpect(status().isCreated)
        reserve(tenant, me, resource, seoul(-3, "10:00"), seoul(-3, "11:00")).andExpect(status().isCreated)
        reserve(tenant, someone, resource, seoul(1, "10:00"), seoul(1, "11:00")).andExpect(status().isCreated)

        send("GET", "${tenant.path}/my-reservations", me)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].start").value(seoul(-3, "10:00").toString()))
            .andExpect(jsonPath("$[1].start").value(seoul(3, "10:00").toString()))
        // 조직 관리자도 구성원이므로 예약할 수 있다.
        reserve(tenant, tenant.admin, resource, seoul(1, "14:00"), seoul(1, "15:00")).andExpect(status().isCreated)
        send("GET", "${tenant.path}/my-reservations", tenant.admin).andExpect(jsonPath("$.length()").value(1))
    }

    @Test
    fun `다른 조직의 자원은 예약할 수 없다`() {
        val mine = newTenant()
        val other = newTenant()
        val otherResource = newResource(other)

        reserve(mine, mine.admin, otherResource, seoul(1, "10:00"), seoul(1, "11:00")).andExpectRejected(404, "NOT_FOUND")
    }
}
