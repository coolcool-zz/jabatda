package io.github.coolcool.jabatda.api

import org.junit.jupiter.api.Test
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.time.LocalDate

/** 자원, 태그, 조직 설정. */
class ResourceApiTest : ApiTestSupport() {
    private fun newTag(tenant: TenantFixture, target: String, name: String): Long =
        send("POST", "${tenant.path}/tags", tenant.admin, """{"target":"$target","name":"$name"}""")
            .andExpect(status().isCreated).body()["id"].asLong()

    @Test
    fun `자원을 만들면 표시 순서의 맨 뒤에 놓이고 목록은 표시 순서대로 나온다`() {
        val tenant = newTenant()
        val tag = newTag(tenant, "RESOURCE", "3층")
        val first = newResource(tenant, "A")
        val second = send(
            "POST", "${tenant.path}/resources", tenant.admin,
            resourceBody(" B ", listOf(tag), """{"unitMinutes":60,"opensAt":"09:00","closesAt":"18:00"}"""),
        )
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.name").value("B"))
            .andExpect(jsonPath("$.displayOrder").value(2))
            .andExpect(jsonPath("$.isActive").value(true))
            .andExpect(jsonPath("$.tagIds[0]").value(tag))
            .andExpect(jsonPath("$.rule.unitMinutes").value(60))
            .andExpect(jsonPath("$.rule.opensAt").value("09:00"))
            .andExpect(jsonPath("$.rule.closesAt").value("18:00"))
            .andExpect(jsonPath("$.nextRule").isEmpty)
            .andExpect(jsonPath("$.nextRuleFrom").isEmpty)
            .body()["id"].asLong()

        send("PUT", "${tenant.path}/resources/order", tenant.admin, """{"resourceIds":[$second,$first]}""")
            .andExpect(status().isNoContent)
        send("GET", "${tenant.path}/resources", tenant.admin)
            .andExpect(jsonPath("$[0].id").value(second))
            .andExpect(jsonPath("$[1].id").value(first))
            .andExpect(jsonPath("$[1].displayOrder").value(2))
    }

    @Test
    fun `표시 순서는 조직의 자원 전부를 한 번씩 넣어야 바뀐다`() {
        val tenant = newTenant()
        val a = newResource(tenant, "A")
        val b = newResource(tenant, "B")

        send("PUT", "${tenant.path}/resources/order", tenant.admin, """{"resourceIds":[$a]}""")
            .andExpectRejected(409, "RESOURCES_CHANGED")
        send("PUT", "${tenant.path}/resources/order", tenant.admin, """{"resourceIds":[$a,$a]}""")
            .andExpectRejected(409, "RESOURCES_CHANGED")
        send("PUT", "${tenant.path}/resources/order", tenant.admin, """{"resourceIds":[$a,$b,999999]}""")
            .andExpectRejected(409, "RESOURCES_CHANGED")
    }

    @Test
    fun `자원의 입력이 규칙에 맞지 않으면 거절한다`() {
        val tenant = newTenant()
        fun create(body: String) = send("POST", "${tenant.path}/resources", tenant.admin, body)

        create(resourceBody("  ")).andExpectRejected(422, "INVALID_INPUT")
        create(resourceBody("가".repeat(51))).andExpectRejected(422, "INVALID_INPUT")
        create(resourceBody("회의실", rule = """{"unitMinutes":25,"opensAt":"00:00","closesAt":"00:00"}"""))
            .andExpectRejected(422, "INVALID_RULE")
        create(resourceBody("회의실", rule = """{"unitMinutes":30,"opensAt":"09:05","closesAt":"18:00"}"""))
            .andExpectRejected(422, "INVALID_INPUT")
        // 9시간은 4시간 단위로 나누어떨어지지 않는다.
        create(resourceBody("회의실", rule = """{"unitMinutes":240,"opensAt":"09:00","closesAt":"18:00"}"""))
            .andExpectRejected(422, "INVALID_RULE")
        create(resourceBody("회의실", listOf(999999))).andExpectRejected(400, "BAD_REQUEST")
        create("""{"name":"회의실"}""").andExpectRejected(400, "BAD_REQUEST")
        // 구성원용 태그는 자원에 붙일 수 없다.
        create(resourceBody("회의실", listOf(newTag(tenant, "MEMBER", "개발팀")))).andExpectRejected(400, "BAD_REQUEST")
    }

    @Test
    fun `비활성 자원은 일반 사용자의 목록에 나오지 않고 예약이 모두 사라진다`() {
        val tenant = newTenant()
        val member = newMember(tenant)
        val resource = newResource(tenant)
        reserve(tenant, member, resource, seoul(1, "10:00"), seoul(1, "11:00")).andExpect(status().isCreated)
        send("GET", "${tenant.path}/resources/$resource/reservation-count", tenant.admin)
            .andExpect(jsonPath("$.count").value(1))

        send("PUT", "${tenant.path}/resources/$resource/active", tenant.admin, """{"isActive":false}""")
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.isActive").value(false))

        send("GET", "${tenant.path}/resources", member).andExpect(jsonPath("$.length()").value(0))
        send("GET", "${tenant.path}/resources?includeInactive=true", tenant.admin).andExpect(jsonPath("$.length()").value(1))
        send("GET", "${tenant.path}/resources/$resource/reservation-count", tenant.admin)
            .andExpect(jsonPath("$.count").value(0))
        reserve(tenant, member, resource, seoul(1, "10:00"), seoul(1, "11:00"))
            .andExpectRejected(409, "RESOURCE_NOT_RESERVABLE")

        // 다시 활성으로 바꿔도 사라진 예약은 돌아오지 않는다.
        send("PUT", "${tenant.path}/resources/$resource/active", tenant.admin, """{"isActive":true}""")
            .andExpect(jsonPath("$.isActive").value(true))
        send("GET", "${tenant.path}/my-reservations", member).andExpect(jsonPath("$.length()").value(0))
    }

    @Test
    fun `자원을 삭제하면 그 자원의 예약도 사라진다`() {
        val tenant = newTenant()
        val member = newMember(tenant)
        val resource = newResource(tenant)
        reserve(tenant, member, resource, seoul(1, "10:00"), seoul(1, "11:00")).andExpect(status().isCreated)

        send("DELETE", "${tenant.path}/resources/$resource", tenant.admin).andExpect(status().isNoContent)

        send("GET", "${tenant.path}/resources?includeInactive=true", tenant.admin).andExpect(jsonPath("$.length()").value(0))
        send("GET", "${tenant.path}/my-reservations", member).andExpect(jsonPath("$.length()").value(0))
        send("DELETE", "${tenant.path}/resources/$resource", tenant.admin).andExpectRejected(404, "NOT_FOUND")
    }

    @Test
    fun `예약 설정을 바꾸면 내일부터 적용되고 새 설정에 맞지 않는 예약만 사라진다`() {
        val tenant = newTenant()
        val member = newMember(tenant)
        val resource = newResource(tenant)
        // 한 시간 단위로 바꾸면: 오늘 예약은 그대로, 모레 10:00~11:00은 맞고, 모레 13:30~14:00은 맞지 않는다.
        reserve(tenant, member, resource, seoul(0, "23:00"), seoul(0, "23:30")).andExpect(status().isCreated)
        reserve(tenant, member, resource, seoul(2, "10:00"), seoul(2, "11:00")).andExpect(status().isCreated)
        reserve(tenant, member, resource, seoul(2, "13:30"), seoul(2, "14:00")).andExpect(status().isCreated)
        val hourly = """{"unitMinutes":60,"opensAt":"00:00","closesAt":"00:00"}"""

        send("POST", "${tenant.path}/resources/$resource/rule-preview", tenant.admin, """{"rule":$hourly}""")
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.lostReservationCount").value(1))
        // 미리 보기는 아무것도 바꾸지 않는다.
        send("GET", "${tenant.path}/my-reservations", member).andExpect(jsonPath("$.length()").value(3))

        send("PUT", "${tenant.path}/resources/$resource", tenant.admin, resourceBody("회의실", rule = hourly))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.rule.unitMinutes").value(30))
            .andExpect(jsonPath("$.nextRule.unitMinutes").value(60))
            .andExpect(jsonPath("$.nextRuleFrom").value(LocalDate.now(SEOUL).plusDays(1).toString()))
        send("GET", "${tenant.path}/my-reservations", member)
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[1].start").value(seoul(2, "10:00").toString()))

        // 내일부터는 새 설정으로 예약을 받는다.
        reserve(tenant, member, resource, seoul(1, "09:30"), seoul(1, "10:00")).andExpectRejected(422, "TIME_NOT_ACCEPTED")
        reserve(tenant, member, resource, seoul(1, "09:00"), seoul(1, "10:00")).andExpect(status().isCreated)

        // 같은 날 원래 설정으로 되돌리면 바꾸기로 한 것이 없어진다.
        send("PUT", "${tenant.path}/resources/$resource", tenant.admin, resourceBody("회의실"))
            .andExpect(jsonPath("$.nextRule").isEmpty)
            .andExpect(jsonPath("$.nextRuleFrom").isEmpty)
    }

    @Test
    fun `태그의 색은 고르지 않으면 회색이고, 색을 주지 않고 고치면 그대로다`() {
        val tenant = newTenant()

        val plain = send("POST", "${tenant.path}/tags", tenant.admin, """{"target":"RESOURCE","name":"3층"}""")
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.color").value("GRAY"))
            .body()["id"].asLong()
        send("POST", "${tenant.path}/tags", tenant.admin, """{"target":"RESOURCE","name":"4층","color":"BLUE"}""")
            .andExpect(jsonPath("$.color").value("BLUE"))
        send("POST", "${tenant.path}/tags", tenant.admin, """{"target":"RESOURCE","name":"5층","color":"PINK"}""")
            .andExpectRejected(400, "BAD_REQUEST")

        send("PUT", "${tenant.path}/tags/$plain", tenant.admin, """{"name":"3층","color":"RED"}""")
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.color").value("RED"))
        send("PUT", "${tenant.path}/tags/$plain", tenant.admin, """{"name":"삼층"}""")
            .andExpect(jsonPath("$.name").value("삼층"))
            .andExpect(jsonPath("$.color").value("RED"))
        send("GET", "${tenant.path}/tags?target=RESOURCE", tenant.admin)
            .andExpect(jsonPath("$[0].color").value("RED"))
            .andExpect(jsonPath("$[1].color").value("BLUE"))
    }

    @Test
    fun `태그 이름은 같은 용도 안에서 겹칠 수 없다`() {
        val tenant = newTenant()
        val tag = newTag(tenant, "RESOURCE", "3층")
        newTag(tenant, "MEMBER", "3층")
        val other = newTag(tenant, "RESOURCE", "4층")

        send("POST", "${tenant.path}/tags", tenant.admin, """{"target":"RESOURCE","name":" 3층 "}""")
            .andExpectRejected(409, "TAG_NAME_TAKEN")
        send("PUT", "${tenant.path}/tags/$other", tenant.admin, """{"name":"3층"}""").andExpectRejected(409, "TAG_NAME_TAKEN")
        send("PUT", "${tenant.path}/tags/$tag", tenant.admin, """{"name":"3층"}""").andExpect(status().isOk)
        send("PUT", "${tenant.path}/tags/$tag", tenant.admin, """{"name":"삼층"}""")
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.name").value("삼층"))
        send("POST", "${tenant.path}/tags", tenant.admin, """{"target":"RESOURCE","name":""}""")
            .andExpectRejected(422, "INVALID_INPUT")
        send("POST", "${tenant.path}/tags", tenant.admin, """{"target":"ROOM","name":"층"}""")
            .andExpectRejected(400, "BAD_REQUEST")

        send("GET", "${tenant.path}/tags?target=RESOURCE", tenant.admin).andExpect(jsonPath("$.length()").value(2))
        send("GET", "${tenant.path}/tags?target=MEMBER", tenant.admin).andExpect(jsonPath("$.length()").value(1))
        send("GET", "${tenant.path}/tags", tenant.admin).andExpect(jsonPath("$.length()").value(3))
        send("GET", "${tenant.path}/tags?target=ROOM", tenant.admin).andExpectRejected(400, "BAD_REQUEST")
    }

    @Test
    fun `태그를 삭제하면 그 태그를 붙이고 있던 자원과 구성원에서 떼어진다`() {
        val tenant = newTenant()
        val resourceTag = newTag(tenant, "RESOURCE", "3층")
        val kept = newTag(tenant, "RESOURCE", "모니터")
        val memberTag = newTag(tenant, "MEMBER", "개발팀")
        val resource = newResource(tenant, "회의실", listOf(resourceTag, kept))
        val member = memberIdOf(newMember(tenant))
        send("PUT", "${tenant.path}/members/$member/tags", tenant.admin, """{"tagIds":[$memberTag]}""")
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.tagIds[0]").value(memberTag))

        send("DELETE", "${tenant.path}/tags/$resourceTag", tenant.admin).andExpect(status().isNoContent)
        send("DELETE", "${tenant.path}/tags/$memberTag", tenant.admin).andExpect(status().isNoContent)

        send("GET", "${tenant.path}/resources", tenant.admin)
            .andExpect(jsonPath("$[?(@.id == $resource)].tagIds.length()").value(1))
            .andExpect(jsonPath("$[?(@.id == $resource)].tagIds[0]").value(kept.toInt()))
        send("GET", "${tenant.path}/members", tenant.admin)
            .andExpect(jsonPath("$[?(@.id == $member)].tagIds.length()").value(0))
    }

    @Test
    fun `조직 이름은 그 조직을 관리할 수 있는 사람이 바꾼다`() {
        val tenant = newTenant()
        send("PUT", tenant.path, tenant.admin, """{"name":" 새 이름 "}""")
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.name").value("새 이름"))
            .andExpect(jsonPath("$.timezone").value("Asia/Seoul"))
        send("PUT", tenant.path, tenant.admin, """{"name":""}""").andExpectRejected(422, "INVALID_INPUT")
        send("GET", tenant.path, tenant.admin).andExpect(jsonPath("$.name").value("새 이름"))
    }
}
