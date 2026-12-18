package io.github.coolcool.jabatda.tag.domain

/**
 * 태그의 색. 태그를 눈으로 구분하는 데만 쓰며 다른 규칙에는 영향을 주지 않는다.
 *
 * 여기에는 색의 이름만 있다. 실제 색 값은 화면이 정한다.
 */
enum class TagColor {
    /** 색을 고르지 않았을 때의 색 */
    GRAY,
    RED,
    YELLOW,
    GREEN,
    BLUE,
}
