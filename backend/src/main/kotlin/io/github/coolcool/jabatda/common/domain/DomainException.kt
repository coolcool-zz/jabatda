package io.github.coolcool.jabatda.common.domain

/** 도메인 규칙 위반. HTTP 응답으로의 변환은 presentation 계층이 한다. */
abstract class DomainException(message: String) : RuntimeException(message)

/** 값이 형식이나 범위 규칙을 지키지 않는다. */
class InvalidValueException(message: String) : DomainException(message)

/** 요청자에게 그 행위를 할 권한이 없다. */
class PermissionDeniedException(message: String) : DomainException(message)

/** 붙일 수 없는 태그를 붙이려 했다. (다른 tenant의 태그이거나 용도가 다른 태그) */
class TagNotAttachableException(message: String) : DomainException(message)
