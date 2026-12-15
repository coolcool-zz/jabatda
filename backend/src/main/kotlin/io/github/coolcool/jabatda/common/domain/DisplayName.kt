package io.github.coolcool.jabatda.common.domain

/** 화면에 보여 주는 이름(tenant 이름, 사용자 이름, 자원 이름, 태그 이름)의 공통 검증. */
object DisplayName {
    /**
     * 앞뒤 공백을 떼고 돌려준다. 비어 있거나 [maxLength]자를 넘으면 예외를 던진다.
     * [label]은 오류 메시지에 쓰는 이름이다. 예: "자원 이름"
     */
    fun normalize(value: String, maxLength: Int, label: String): String {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) {
            throw InvalidValueException("${label}은(는) 비어 있을 수 없다.")
        }
        if (trimmed.length > maxLength) {
            throw InvalidValueException("${label}은(는) ${maxLength}자를 넘을 수 없다.")
        }
        return trimmed
    }
}
