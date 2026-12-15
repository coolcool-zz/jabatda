package io.github.coolcool.jabatda.reservation.domain

import io.github.coolcool.jabatda.common.domain.InvalidValueException
import java.time.Instant

/**
 * 예약 시간. 시작 시각은 포함하고 끝 시각은 포함하지 않는 구간이다.
 * 시작이 끝보다 앞서야 한다. 이미 지난 시간인지는 검사하지 않는다.
 */
data class TimeSlot(
    val start: Instant,
    val end: Instant,
) {
    init {
        if (!start.isBefore(end)) {
            throw InvalidValueException("예약 시간은 시작이 끝보다 앞서야 한다.")
        }
    }

    /**
     * 두 예약 시간이 겹치는가. 한쪽의 끝과 다른 쪽의 시작이 같으면 겹치지 않는다.
     * 10시~11시와 11시~12시는 겹치지 않는다.
     */
    fun overlaps(other: TimeSlot): Boolean = start.isBefore(other.end) && other.start.isBefore(end)

    /** [now]에 이미 시작했는가. 시작 시각이 되는 순간부터 시작한 것으로 본다. */
    fun hasStarted(now: Instant): Boolean = !now.isBefore(start)
}
