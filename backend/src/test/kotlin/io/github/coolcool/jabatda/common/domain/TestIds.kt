package io.github.coolcool.jabatda.common.domain

/**
 * 테스트용. DB가 발급하는 `id`를 저장한 것처럼 채운다.
 * 가짜 리포지토리가 `save`에서 쓴다.
 */
fun <T : Any> T.withGeneratedId(id: Long): T {
    val field = this::class.java.getDeclaredField("id")
    field.isAccessible = true
    field.set(this, id)
    return this
}
