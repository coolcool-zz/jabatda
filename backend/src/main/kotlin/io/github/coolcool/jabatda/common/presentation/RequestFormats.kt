package io.github.coolcool.jabatda.common.presentation

import io.github.coolcool.jabatda.common.domain.InvalidValueException
import io.github.coolcool.jabatda.common.domain.ReservationRule
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.Pattern
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/*
 * 여러 컨텍스트의 요청 DTO가 함께 쓰는 입력 형식. 여기서의 검증은 사용자에게 무엇이 틀렸는지 알려 주기 위한 것이고,
 * 값이 규칙에 맞는지의 최종 판단은 도메인이 한다.
 */

/** 사람이 직접 입력하는 ID(로그인 ID, tenant ID)의 형식. 도메인의 `IdentifierFormat`과 같다. */
const val IDENTIFIER_PATTERN = "^[a-z][a-z0-9._-]{3,19}$"

const val LOGIN_ID_MESSAGE = "ID는 4~20자이고 영문 소문자로 시작해야 하며, 영문 소문자, 숫자, . _ - 만 쓸 수 있습니다."

const val TENANT_ID_MESSAGE = "조직 ID는 4~20자이고 영문 소문자로 시작해야 하며, 영문 소문자, 숫자, . _ - 만 쓸 수 있습니다."

/** 영문, 숫자, 특수문자를 모두 포함하는가. 길이는 따로 본다. */
const val PASSWORD_PATTERN = "^(?=.*[A-Za-z])(?=.*[0-9])(?=.*[^A-Za-z0-9\\s]).*$"

const val PASSWORD_MESSAGE = "비밀번호는 8~64자이고 영문, 숫자, 특수문자를 모두 포함해야 합니다."

const val EMAIL_PATTERN = "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$"

const val EMAIL_MESSAGE = "이메일 형식이 올바르지 않습니다."

/** 예약 설정이 규칙에 맞지 않는다. */
class InvalidRuleException : RuntimeException("예약 설정이 규칙에 맞지 않는다.")

/** 고를 수 없는 시간대다. */
class InvalidTimezoneException : RuntimeException("고를 수 없는 시간대다.")

/** `Asia/Seoul` 같은 지역 이름만 받는다. */
fun timezoneOf(value: String): ZoneId {
    if (value !in ZoneId.getAvailableZoneIds()) {
        throw InvalidTimezoneException()
    }
    return ZoneId.of(value)
}

private val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

/** 예약 설정. 시각은 `HH:mm`으로 주고받는다. */
data class RuleBody(
    @field:Min(10, message = RULE_UNIT_MESSAGE)
    @field:Max(1440, message = RULE_UNIT_MESSAGE)
    val unitMinutes: Int,
    @field:Pattern(regexp = TIME_PATTERN, message = RULE_TIME_MESSAGE)
    val opensAt: String,
    @field:Pattern(regexp = TIME_PATTERN, message = RULE_TIME_MESSAGE)
    val closesAt: String,
) {
    fun toRule(): ReservationRule =
        try {
            ReservationRule(unitMinutes, LocalTime.parse(opensAt, TIME_FORMAT), LocalTime.parse(closesAt, TIME_FORMAT))
        } catch (e: InvalidValueException) {
            throw InvalidRuleException()
        }

    companion object {
        private const val TIME_PATTERN = "^([01]\\d|2[0-3]):[0-5]0$"
        private const val RULE_UNIT_MESSAGE = "예약 단위 시간은 10분 이상 하루 이하이고 10분으로 나누어떨어져야 합니다."
        private const val RULE_TIME_MESSAGE = "시작 시각과 종료 시각은 10분 단위로 정해야 합니다."

        fun from(rule: ReservationRule) =
            RuleBody(rule.unitMinutes, rule.opensAt.format(TIME_FORMAT), rule.closesAt.format(TIME_FORMAT))
    }
}
