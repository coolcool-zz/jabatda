package io.github.coolcool.jabatda.tenant.domain

import io.github.coolcool.jabatda.common.domain.DisplayName
import io.github.coolcool.jabatda.common.domain.InvalidValueException
import io.github.coolcool.jabatda.common.domain.TenantId
import java.time.ZoneId

/**
 * 시스템을 쓰는 조직 하나. 데이터가 격리되는 단위다.
 *
 * tenant만 따로 만들지 않는다. 첫 `ADMIN`이 될 `User`, `Member`와 함께 만들어야 하며,
 * 그 보장은 여러 애그리거트에 걸치므로 도메인 서비스가 맡는다.
 */
class Tenant(
    id: TenantId,
    name: String,
    timezone: ZoneId = DEFAULT_TIMEZONE,
) {
    /** 만드는 사람이 직접 입력한다. 시스템 전체에서 유일하고 바뀌지 않는다. */
    val id: TenantId = id

    /** 화면에 보여 주는 조직 이름. 다른 tenant와 겹쳐도 된다. */
    var name: String = DisplayName.normalize(name, NAME_MAX_LENGTH, "tenant 이름")
        private set

    /**
     * 이 tenant의 시간대. 날짜와 시각("오늘", 예약 가능 시간, 예약 설정이 바뀌는 날)은 모두 이 시간대로 읽는다.
     * `Asia/Seoul` 같은 지역 이름만 받는다. 만든 뒤에 바꾸는 기능은 없다.
     */
    val timezone: ZoneId = requireRegion(timezone)

    fun rename(name: String) {
        this.name = DisplayName.normalize(name, NAME_MAX_LENGTH, "tenant 이름")
    }

    override fun equals(other: Any?): Boolean = this === other || (other is Tenant && id == other.id)

    override fun hashCode(): Int = id.hashCode()

    companion object {
        const val NAME_MAX_LENGTH = 50

        /** 시간대를 고르지 않았을 때의 값. 한국 시간이다. */
        val DEFAULT_TIMEZONE: ZoneId = ZoneId.of("Asia/Seoul")

        private fun requireRegion(timezone: ZoneId): ZoneId {
            if (timezone.id !in ZoneId.getAvailableZoneIds()) {
                throw InvalidValueException("시간대는 'Asia/Seoul' 같은 지역 이름이어야 한다.")
            }
            return timezone
        }
    }
}
