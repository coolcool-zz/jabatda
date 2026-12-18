package io.github.coolcool.jabatda.common.presentation

import io.github.coolcool.jabatda.common.application.NotFoundException
import io.github.coolcool.jabatda.common.application.PasswordChangeRequiredException
import io.github.coolcool.jabatda.common.application.UnauthenticatedException
import io.github.coolcool.jabatda.common.domain.DomainException
import io.github.coolcool.jabatda.common.domain.InvalidValueException
import io.github.coolcool.jabatda.common.domain.PermissionDeniedException
import io.github.coolcool.jabatda.common.domain.TagNotAttachableException
import io.github.coolcool.jabatda.member.application.AccountLockedException
import io.github.coolcool.jabatda.member.application.InvalidCredentialsException
import io.github.coolcool.jabatda.member.domain.EmailAlreadyUsedException
import io.github.coolcool.jabatda.member.domain.InvitationAlreadyUsedException
import io.github.coolcool.jabatda.member.domain.InvitationExpiredException
import io.github.coolcool.jabatda.member.domain.InvitationKindMismatchException
import io.github.coolcool.jabatda.member.domain.InvitationRevokedException
import io.github.coolcool.jabatda.member.domain.LastAdminException
import io.github.coolcool.jabatda.member.domain.LoginIdAlreadyUsedException
import io.github.coolcool.jabatda.member.domain.RefreshTokenExpiredException
import io.github.coolcool.jabatda.member.domain.UserNotDeletableException
import io.github.coolcool.jabatda.reservation.domain.ReservationAlreadyStartedException
import io.github.coolcool.jabatda.reservation.domain.ReservationConflictException
import io.github.coolcool.jabatda.reservation.domain.ReservationTimeNotAcceptedException
import io.github.coolcool.jabatda.reservation.domain.ResourceNotReservableException
import io.github.coolcool.jabatda.resource.domain.ResourceOrderIncompleteException
import io.github.coolcool.jabatda.tag.domain.TagNameAlreadyUsedException
import io.github.coolcool.jabatda.tenant.domain.TenantIdAlreadyUsedException
import org.slf4j.LoggerFactory
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.dao.PessimisticLockingFailureException
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.method.annotation.HandlerMethodValidationException
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException

/**
 * 예외를 거절 응답(`{ code, message }`)으로 바꾸는 단 한 곳.
 *
 * 도메인 예외의 메시지는 개발자가 읽는 글이라 응답에 싣지 않는다. 사용자에게 보여 줄 문구는 여기서 정한다.
 */
@RestControllerAdvice
class ApiExceptionHandler {
    private val log = LoggerFactory.getLogger(javaClass)

    @ExceptionHandler(DomainException::class)
    fun handle(e: DomainException): ResponseEntity<ErrorBody> =
        when (e) {
            is PermissionDeniedException -> forbidden()
            is TagNotAttachableException -> badRequest()
            is InvalidValueException -> reject(UNPROCESSABLE, "INVALID_VALUE", "입력한 값이 규칙에 맞지 않습니다. 다시 확인해 주세요.")

            // 쓸 수 없는 초대는 왜 쓸 수 없는지 알려 주지 않고 없다고 답한다.
            is InvitationExpiredException, is InvitationRevokedException, is InvitationKindMismatchException -> notFound()
            is InvitationAlreadyUsedException -> reject(HttpStatus.CONFLICT, "INVITATION_USED", "이미 쓰인 초대 링크입니다.")
            is RefreshTokenExpiredException -> unauthenticated()

            is LoginIdAlreadyUsedException -> reject(HttpStatus.CONFLICT, "LOGIN_ID_TAKEN", "이미 쓰이고 있는 ID입니다.")
            is EmailAlreadyUsedException -> reject(HttpStatus.CONFLICT, "EMAIL_TAKEN", "이미 쓰이고 있는 이메일입니다.")
            is TenantIdAlreadyUsedException ->
                reject(HttpStatus.CONFLICT, "TENANT_ID_TAKEN", "이미 쓰이고 있는 조직 ID입니다.")
            is TagNameAlreadyUsedException -> reject(HttpStatus.CONFLICT, "TAG_NAME_TAKEN", "같은 이름의 태그가 이미 있습니다.")
            is LastAdminException ->
                reject(HttpStatus.CONFLICT, "LAST_ADMIN", "조직에 한 명뿐인 관리자는 역할을 빼거나 삭제할 수 없습니다.")
            is UserNotDeletableException ->
                reject(HttpStatus.CONFLICT, "INITIAL_ADMIN", "최초의 전체 관리자 계정은 삭제할 수 없습니다.")
            is ResourceOrderIncompleteException ->
                reject(HttpStatus.CONFLICT, "RESOURCES_CHANGED", "자원 목록이 바뀌었습니다. 새로고침한 뒤 다시 해 주세요.")

            is ResourceNotReservableException ->
                reject(HttpStatus.CONFLICT, "RESOURCE_NOT_RESERVABLE", "지금은 예약할 수 없는 자원입니다.")
            is ReservationConflictException ->
                reject(HttpStatus.CONFLICT, "RESERVATION_CONFLICT", "그 시간에 이미 다른 예약이 있습니다. 다른 시간을 골라 주세요.")
            is ReservationAlreadyStartedException ->
                reject(HttpStatus.CONFLICT, "ALREADY_STARTED", "이미 시작한 예약은 취소할 수 없습니다.")
            is ReservationTimeNotAcceptedException ->
                reject(UNPROCESSABLE, "TIME_NOT_ACCEPTED", "예약 시간이 이 자원의 예약 가능 시간과 예약 단위에 맞지 않습니다.")

            else -> {
                log.error("응답으로 바꾸는 방법을 정하지 않은 도메인 예외", e)
                internalError()
            }
        }

    @ExceptionHandler(NotFoundException::class)
    fun handle(e: NotFoundException) = notFound()

    @ExceptionHandler(UnauthenticatedException::class)
    fun handle(e: UnauthenticatedException) = unauthenticated()

    @ExceptionHandler(PasswordChangeRequiredException::class)
    fun handle(e: PasswordChangeRequiredException) =
        reject(HttpStatus.FORBIDDEN, "PASSWORD_CHANGE_REQUIRED", "새 비밀번호를 먼저 정해야 합니다.")

    @ExceptionHandler(InvalidCredentialsException::class)
    fun handle(e: InvalidCredentialsException): ResponseEntity<ErrorBody> {
        val message = when (e.reason) {
            InvalidCredentialsException.Reason.LOGIN -> "아이디 또는 비밀번호가 올바르지 않습니다."
            InvalidCredentialsException.Reason.CURRENT_PASSWORD -> "현재 비밀번호가 올바르지 않습니다."
            InvalidCredentialsException.Reason.PASSWORD -> "비밀번호가 올바르지 않습니다."
        }
        return reject(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", message)
    }

    @ExceptionHandler(AccountLockedException::class)
    fun handle(e: AccountLockedException) = reject(
        HttpStatus.LOCKED,
        "ACCOUNT_LOCKED",
        "비밀번호를 여러 번 틀려 계정이 잠겼습니다. 관리자에게 비밀번호 초기화를 요청해 주세요.",
    )

    @ExceptionHandler(InvalidRuleException::class)
    fun handle(e: InvalidRuleException) = reject(
        UNPROCESSABLE,
        "INVALID_RULE",
        "예약 가능 시간의 길이가 예약 단위 시간으로 나누어떨어지지 않습니다.",
    )

    @ExceptionHandler(InvalidTimezoneException::class)
    fun handle(e: InvalidTimezoneException) = reject(UNPROCESSABLE, "INVALID_TIMEZONE", "시간대를 목록에서 골라 주세요.")

    /** 요청 DTO의 형식 검증(`@Valid`)에 걸렸다. 걸린 항목 가운데 첫 번째의 문구를 보여 준다. */
    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handle(e: MethodArgumentNotValidException): ResponseEntity<ErrorBody> {
        val message = e.bindingResult.fieldErrors.firstOrNull()?.defaultMessage ?: "입력한 값을 다시 확인해 주세요."
        return reject(UNPROCESSABLE, "INVALID_INPUT", message)
    }

    @ExceptionHandler(HandlerMethodValidationException::class)
    fun handle(e: HandlerMethodValidationException) =
        reject(UNPROCESSABLE, "INVALID_INPUT", "입력한 값을 다시 확인해 주세요.")

    /** 본문을 읽을 수 없거나(JSON이 아님, 필수 항목 없음, 타입이 다름) 주소의 값이 형식에 맞지 않는다. */
    @ExceptionHandler(HttpMessageNotReadableException::class, MethodArgumentTypeMismatchException::class)
    fun handleUnreadable(e: Exception) = badRequest()

    /**
     * DB 제약이나 락에 걸렸다. 사전 조회를 통과한 두 요청이 동시에 들어와 나중 것이 유니크 제약에 걸린 경우다.
     * 어느 제약인지 가려내지 않고 다시 시도하라고 답한다. 다시 시도하면 사전 조회에서 정확한 이유로 거절된다.
     */
    @ExceptionHandler(DataIntegrityViolationException::class, PessimisticLockingFailureException::class)
    fun handleConflict(e: Exception) =
        reject(HttpStatus.CONFLICT, "CONFLICT", "다른 요청과 겹쳐 처리하지 못했습니다. 잠시 뒤 다시 시도해 주세요.")

    /** 그 밖의 예외. Spring이 상태 코드를 정해 둔 예외(없는 주소, 허용하지 않는 메서드 등)는 그 상태 코드를 따른다. */
    @ExceptionHandler(Exception::class)
    fun handleOther(e: Exception): ResponseEntity<ErrorBody> {
        if (e is org.springframework.web.ErrorResponse) {
            return when (e.statusCode.value()) {
                HttpStatus.NOT_FOUND.value() -> notFound()
                HttpStatus.BAD_REQUEST.value() -> badRequest()
                HttpStatus.METHOD_NOT_ALLOWED.value() ->
                    reject(HttpStatus.METHOD_NOT_ALLOWED, "METHOD_NOT_ALLOWED", "허용하지 않는 요청 방식입니다.")
                else -> ResponseEntity.status(e.statusCode).body(ErrorBody("REQUEST_REJECTED", "요청을 처리하지 못했습니다."))
            }
        }
        log.error("처리하지 못한 예외", e)
        return internalError()
    }

    private fun notFound() = reject(HttpStatus.NOT_FOUND, "NOT_FOUND", "찾을 수 없습니다.")

    private fun forbidden() = reject(HttpStatus.FORBIDDEN, "FORBIDDEN", "권한이 없습니다.")

    private fun badRequest() = reject(HttpStatus.BAD_REQUEST, "BAD_REQUEST", "요청 형식이 올바르지 않습니다.")

    private fun unauthenticated() = reject(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "로그인이 필요합니다.")

    private fun internalError() =
        reject(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "서버에서 문제가 생겼습니다. 잠시 뒤 다시 시도해 주세요.")

    private fun reject(status: HttpStatus, code: String, message: String): ResponseEntity<ErrorBody> =
        ResponseEntity.status(status).body(ErrorBody(code, message))

    private companion object {
        val UNPROCESSABLE = HttpStatus.UNPROCESSABLE_CONTENT
    }
}
