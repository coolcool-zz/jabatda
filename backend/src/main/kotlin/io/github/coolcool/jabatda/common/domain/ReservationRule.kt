package io.github.coolcool.jabatda.common.domain

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * 예약 설정. 자원 하나가 예약을 어떤 단위로, 하루 중 언제 받는지를 정한다.
 *
 * - [unitMinutes]: 예약 단위 시간. 10분의 배수이고 10분~하루(1440분)다. 예약은 이 길이의 "칸"을 이어 붙인 것이다.
 * - [opensAt]~[closesAt]: 예약 가능 시간. 10분 단위다. 둘이 같으면 하루 종일이고,
 *   [closesAt]이 [opensAt]보다 이르면 다음 날의 그 시각까지다.
 * - 예약 가능 시간의 길이는 [unitMinutes]로 나누어떨어져야 한다. 칸은 [opensAt]부터 센다.
 *
 * 자원(`resource`)이 갖고 예약(`reservation`)이 판단에 쓰는 값이라 두 컨텍스트가 함께 쓰는 자리에 둔다.
 */
data class ReservationRule(
    val unitMinutes: Int = DEFAULT_UNIT_MINUTES,
    val opensAt: LocalTime = LocalTime.MIDNIGHT,
    val closesAt: LocalTime = LocalTime.MIDNIGHT,
) {
    init {
        if (unitMinutes !in MIN_UNIT_MINUTES..MINUTES_PER_DAY || unitMinutes % TIME_STEP_MINUTES != 0) {
            throw InvalidValueException("예약 단위 시간은 10분의 배수이고 10분에서 하루(1440분) 사이여야 한다.")
        }
        if (!isOnTimeStep(opensAt) || !isOnTimeStep(closesAt)) {
            throw InvalidValueException("예약 가능 시간은 10분 단위로 정해야 한다.")
        }
        if (windowMinutes % unitMinutes != 0) {
            throw InvalidValueException("예약 가능 시간의 길이는 예약 단위 시간으로 나누어떨어져야 한다.")
        }
    }

    /** 예약 가능 시간의 길이(분). 하루 종일이면 1440이다. */
    val windowMinutes: Int
        get() {
            val difference = (closesAt.toSecondOfDay() - opensAt.toSecondOfDay()) / SECONDS_PER_MINUTE
            return if (difference <= 0) difference + MINUTES_PER_DAY else difference
        }

    /** 하루 종일 예약을 받는가. 그렇다면 날을 넘겨 이어지는 예약도 받는다. */
    val isAllDay: Boolean
        get() = windowMinutes == MINUTES_PER_DAY

    /**
     * [start]에서 시작하는 칸이 있으면 그 칸이 끝나는 시각을, 없으면 `null`을 돌려준다.
     * [start]는 tenant의 시간대로 읽은 시각이다.
     *
     * 예약 가능 시간이 자정을 넘기는 설정에서는 전날에 열린 예약 가능 시간에 속한 칸도 있으므로,
     * 그날과 전날에 열린 예약 가능 시간을 모두 본다.
     */
    fun slotEndFrom(start: LocalDateTime): LocalDateTime? {
        if (start.second != 0 || start.nano != 0) {
            return null
        }
        val opensToday = start.toLocalDate().atTime(opensAt)
        val startsSlot = listOf(opensToday, opensToday.minusDays(1)).any { opens ->
            val offset = Duration.between(opens, start).toMinutes()
            offset in 0 until windowMinutes && offset % unitMinutes == 0L
        }
        return if (startsSlot) start.plusMinutes(unitMinutes.toLong()) else null
    }

    companion object {
        const val DEFAULT_UNIT_MINUTES = 30
        const val MIN_UNIT_MINUTES = 10
        const val TIME_STEP_MINUTES = 10
        private const val MINUTES_PER_DAY = 1440
        private const val SECONDS_PER_MINUTE = 60

        private fun isOnTimeStep(time: LocalTime): Boolean =
            time.second == 0 && time.nano == 0 && time.minute % TIME_STEP_MINUTES == 0
    }
}

/** 바꾸기로 해 둔 예약 설정. [from]부터 [rule]이 적용된다. */
data class ScheduledReservationRule(
    val rule: ReservationRule,
    val from: LocalDate,
)

/**
 * 자원의 예약 설정과 그 변경 예정. 예약 설정을 바꾸면 다음 날부터 적용되므로, 지금 설정([current])과
 * 바꾸기로 해 둔 설정([next])을 함께 가진다. 그보다 앞선 이력은 남기지 않는다.
 */
data class ReservationRuleSchedule(
    val current: ReservationRule = ReservationRule(),
    val next: ScheduledReservationRule? = null,
) {
    /** [date]에 적용되는 예약 설정. */
    fun on(date: LocalDate): ReservationRule =
        if (next != null && !date.isBefore(next.from)) next.rule else current

    /**
     * 예약 설정을 [newRule]로 바꾼 결과. [newRule]은 [today]의 다음 날부터 적용된다.
     *
     * - 바꾸기로 해 둔 설정이 이미 적용되기 시작했다면(오늘이 그날이거나 그 뒤) 그것을 지금 설정으로 옮긴 뒤 바꾼다.
     * - 아직 적용 전이라면 바꾸기로 해 둔 설정을 새 값으로 갈아 끼운다.
     * - [newRule]이 지금 설정과 같으면 바꾸기로 해 둔 설정을 없앤다.
     */
    fun changedTo(newRule: ReservationRule, today: LocalDate): ReservationRuleSchedule {
        val effective = on(today)
        if (newRule == effective) {
            return ReservationRuleSchedule(effective)
        }
        return ReservationRuleSchedule(effective, ScheduledReservationRule(newRule, today.plusDays(1)))
    }

    /**
     * [start]~[end]가 예약 설정에 맞는 예약 시간인가. [timezone]은 tenant의 시간대다.
     *
     * 시작부터 칸을 하나씩 이어 가서 끝에 딱 닿아야 한다. 칸마다 그 칸이 시작하는 날의 설정으로 검사하므로,
     * 설정이 바뀌는 날을 걸친 예약은 앞 설정의 마지막 칸이 끝나는 시각이 새 설정의 칸이 시작하는 시각이어야 한다.
     * 하루 종일이 아닌 설정에서는 예약 가능 시간이 끝나면 이어지는 칸이 없으므로 날을 넘기는 예약을 받지 않는다.
     *
     * 시각은 시간대의 벽시계 시각으로 계산하고, 서머타임 전환일을 따로 다루지 않는다.
     * 건너뛰는 시각의 칸은 받지 않고, 겹치는 시각의 칸은 실제 길이가 한 시간 길어진다.
     */
    fun accepts(start: Instant, end: Instant, timezone: ZoneId): Boolean {
        val localEnd = LocalDateTime.ofInstant(end, timezone)
        var cursor = LocalDateTime.ofInstant(start, timezone)
        if (!cursor.isBefore(localEnd)) {
            return false
        }
        while (cursor.isBefore(localEnd)) {
            cursor = on(cursor.toLocalDate()).slotEndFrom(cursor) ?: return false
        }
        return cursor == localEnd
    }
}
