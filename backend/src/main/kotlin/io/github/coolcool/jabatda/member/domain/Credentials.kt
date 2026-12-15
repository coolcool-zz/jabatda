package io.github.coolcool.jabatda.member.domain

import io.github.coolcool.jabatda.common.domain.IdentifierFormat
import io.github.coolcool.jabatda.common.domain.InvalidValueException

/** 로그인할 때 쓰는 ID. 시스템 전체에서 유일하다. */
@JvmInline
value class LoginId(val value: String) {
    init {
        if (!IdentifierFormat.matches(value)) {
            throw InvalidValueException("로그인 ID는 4~20자이고 영문 소문자로 시작하며 영문 소문자, 숫자, '.', '_', '-'만 쓸 수 있다.")
        }
    }

    override fun toString(): String = value
}

/** 이메일. 시스템 전체에서 유일하다. */
@JvmInline
value class Email(val value: String) {
    init {
        if (value.length > MAX_LENGTH || !PATTERN.matches(value)) {
            throw InvalidValueException("이메일 형식이 올바르지 않다.")
        }
    }

    override fun toString(): String = value

    companion object {
        const val MAX_LENGTH = 254
        private val PATTERN = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
    }
}

/**
 * 비밀번호 규칙을 통과한 비밀번호 원문. 저장하지 않으며 [PasswordHasher]로 해시해서만 쓴다.
 * 8자 이상 64자 이하이고 영문, 숫자, 특수문자를 모두 포함하며, 로그인 ID와 같을 수 없다.
 */
@JvmInline
value class RawPassword private constructor(val value: String) {

    override fun toString(): String = "RawPassword(****)"

    companion object {
        const val MIN_LENGTH = 8
        const val MAX_LENGTH = 64

        fun of(value: String, loginId: LoginId): RawPassword {
            if (value.length !in MIN_LENGTH..MAX_LENGTH) {
                throw InvalidValueException("비밀번호는 ${MIN_LENGTH}자 이상 ${MAX_LENGTH}자 이하여야 한다.")
            }
            val hasLetter = value.any { it in 'a'..'z' || it in 'A'..'Z' }
            val hasDigit = value.any { it in '0'..'9' }
            val hasSpecial = value.any { !it.isLetterOrDigit() && !it.isWhitespace() }
            if (!hasLetter || !hasDigit || !hasSpecial) {
                throw InvalidValueException("비밀번호는 영문, 숫자, 특수문자를 모두 포함해야 한다.")
            }
            if (value == loginId.value) {
                throw InvalidValueException("비밀번호는 로그인 ID와 같을 수 없다.")
            }
            return RawPassword(value)
        }
    }
}

/** 해시한 비밀번호. */
@JvmInline
value class PasswordHash(val value: String) {
    override fun toString(): String = "PasswordHash(****)"

    companion object {
        const val MAX_LENGTH = 255
    }
}

/** 비밀번호를 해시하고 대조한다. 구현은 infrastructure 계층에 둔다. */
interface PasswordHasher {
    fun hash(password: RawPassword): PasswordHash

    /** [rawPassword]가 [hash]를 만든 비밀번호와 같은가. */
    fun matches(rawPassword: String, hash: PasswordHash): Boolean
}

/** 비밀번호 확인 결과. */
enum class PasswordCheckResult {
    /** 맞았다. */
    MATCHED,

    /** 틀렸다. 계정은 아직 잠기지 않았다. */
    MISMATCHED,

    /** 계정이 잠겨 있다. 이번에 틀려서 잠긴 경우도 포함한다. */
    LOCKED,
}
