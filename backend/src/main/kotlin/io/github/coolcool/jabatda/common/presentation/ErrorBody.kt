package io.github.coolcool.jabatda.common.presentation

/** 거절 응답의 본문. [code]는 화면이 거절의 종류를 구분하는 값이고, [message]는 사용자에게 그대로 보여 주는 문구다. */
data class ErrorBody(
    val code: String,
    val message: String,
)
