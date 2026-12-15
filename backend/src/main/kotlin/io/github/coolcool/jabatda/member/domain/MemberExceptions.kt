package io.github.coolcool.jabatda.member.domain

import io.github.coolcool.jabatda.common.domain.DomainException

/** 삭제할 수 없는 계정을 삭제하려 했다. */
class UserNotDeletableException(message: String) : DomainException(message)

/** 만료된 초대다. */
class InvitationExpiredException : DomainException("만료된 초대다.")

/** 폐기된 초대다. */
class InvitationRevokedException : DomainException("폐기된 초대다.")

/** 이미 쓰인 tenant 생성 초대다. */
class InvitationAlreadyUsedException : DomainException("이미 쓰인 초대다.")

/** 만료된 갱신 토큰이다. */
class RefreshTokenExpiredException : DomainException("만료된 갱신 토큰이다.")

/** 초대의 종류가 수락하려는 방식과 다르다. (구성원 초대로 tenant를 만들려 하거나 그 반대) */
class InvitationKindMismatchException : DomainException("이 초대로는 할 수 없는 가입 방식이다.")

/** 이미 쓰이고 있는 로그인 ID다. */
class LoginIdAlreadyUsedException : DomainException("이미 쓰이고 있는 로그인 ID다.")

/** 이미 쓰이고 있는 이메일이다. */
class EmailAlreadyUsedException : DomainException("이미 쓰이고 있는 이메일이다.")

/** tenant의 마지막 관리자라서 역할을 바꾸거나 계정을 삭제할 수 없다. */
class LastAdminException : DomainException("tenant에는 관리자가 한 명 이상 있어야 한다.")
