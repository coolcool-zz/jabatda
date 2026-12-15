package io.github.coolcool.jabatda.common.domain

/**
 * 사람이 직접 입력하는 식별자(`Tenant.id`, `User.loginId`)의 공통 형식.
 * 4~20자이고 영문 소문자로 시작하며 영문 소문자, 숫자, `.`, `_`, `-`만 쓴다.
 * 대문자는 소문자로 바꾸지 않고 거절한다.
 */
object IdentifierFormat {
    const val MAX_LENGTH = 20
    private val PATTERN = Regex("^[a-z][a-z0-9._-]{3,19}$")

    fun matches(value: String): Boolean = PATTERN.matches(value)
}

/** tenant를 구분하는 값. 만드는 사람이 직접 입력하며 바뀌지 않는다. */
@JvmInline
value class TenantId(val value: String) {
    init {
        if (!IdentifierFormat.matches(value)) {
            throw InvalidValueException("tenant ID는 4~20자이고 영문 소문자로 시작하며 영문 소문자, 숫자, '.', '_', '-'만 쓸 수 있다.")
        }
    }

    override fun toString(): String = value
}

// 아래 ID는 DB가 발급한다. 아직 저장되지 않은 객체의 ID 값은 0이다.

@JvmInline
value class UserId(val value: Long)

@JvmInline
value class MemberId(val value: Long)

@JvmInline
value class TagId(val value: Long)

@JvmInline
value class ResourceId(val value: Long)

@JvmInline
value class ReservationId(val value: Long)
