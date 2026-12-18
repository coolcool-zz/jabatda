package io.github.coolcool.jabatda.common.application

/** 요청한 대상이 없다. 요청자가 볼 수 없는 대상도 없는 것과 똑같이 다룬다. */
class NotFoundException : RuntimeException("요청한 대상이 없다.")

/** 로그인하지 않았거나 로그인이 더는 유효하지 않다. */
class UnauthenticatedException : RuntimeException("로그인이 필요하다.")

/** 임시 비밀번호 상태다. 새 비밀번호를 정하기 전에는 다른 기능을 쓸 수 없다. */
class PasswordChangeRequiredException : RuntimeException("새 비밀번호를 먼저 정해야 한다.")
