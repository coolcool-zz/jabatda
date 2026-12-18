package io.github.coolcool.jabatda.common.presentation

import io.github.coolcool.jabatda.common.application.Caller
import io.github.coolcool.jabatda.common.application.CallerLoader
import io.github.coolcool.jabatda.common.application.NotFoundException
import io.github.coolcool.jabatda.common.application.PasswordChangeRequiredException
import io.github.coolcool.jabatda.common.application.TenantDirectory
import io.github.coolcool.jabatda.common.application.TenantScope
import io.github.coolcool.jabatda.common.application.UnauthenticatedException
import io.github.coolcool.jabatda.common.domain.InvalidValueException
import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.common.domain.UserId
import org.springframework.context.annotation.Configuration
import org.springframework.core.MethodParameter
import org.springframework.stereotype.Component
import org.springframework.web.bind.support.WebDataBinderFactory
import org.springframework.web.context.request.NativeWebRequest
import org.springframework.web.context.request.RequestAttributes
import org.springframework.web.method.support.HandlerMethodArgumentResolver
import org.springframework.web.method.support.ModelAndViewContainer
import org.springframework.web.servlet.HandlerMapping
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer

/**
 * 임시 비밀번호 상태에서도 쓸 수 있는 API의 [Caller] 파라미터에 붙인다.
 * 붙이지 않은 API는 임시 비밀번호 상태의 요청을 거절한다.
 */
@Target(AnnotationTarget.VALUE_PARAMETER)
@Retention(AnnotationRetention.RUNTIME)
annotation class AllowPasswordChangePending

/** 주소에 적힌 tenant ID를 읽는다. 형식이 틀린 ID는 없는 tenant와 똑같이 다룬다. */
fun tenantIdOrNotFound(raw: String): TenantId =
    try {
        TenantId(raw)
    } catch (e: InvalidValueException) {
        throw NotFoundException()
    }

/** 컨트롤러 메서드의 [Caller] 파라미터를 채운다. 접근 토큰에 담긴 사용자 ID로 요청자를 읽는다. */
@Component
class CallerArgumentResolver(
    private val callerLoader: CallerLoader,
) : HandlerMethodArgumentResolver {
    override fun supportsParameter(parameter: MethodParameter): Boolean =
        parameter.parameterType == Caller::class.java

    override fun resolveArgument(
        parameter: MethodParameter,
        mavContainer: ModelAndViewContainer?,
        webRequest: NativeWebRequest,
        binderFactory: WebDataBinderFactory?,
    ): Caller {
        val caller = load(webRequest)
        if (caller.mustChangePassword && !parameter.hasParameterAnnotation(AllowPasswordChangePending::class.java)) {
            throw PasswordChangeRequiredException()
        }
        return caller
    }

    /** 접근 토큰의 주인(`sub`)은 사용자 ID다. 토큰은 유효해도 그 사이 계정이 삭제되었으면 로그인하지 않은 것으로 본다. */
    fun load(webRequest: NativeWebRequest): Caller {
        val userId = webRequest.userPrincipal?.name?.toLongOrNull() ?: throw UnauthenticatedException()
        return callerLoader.load(UserId(userId)) ?: throw UnauthenticatedException()
    }
}

/**
 * 컨트롤러 메서드의 [TenantScope] 파라미터를 채운다. 주소의 `{tenantId}`가 가리키는 tenant를 찾는다.
 * 없는 tenant와 요청자가 볼 수 없는 tenant를 구분하지 않고 둘 다 없다고 답한다.
 */
@Component
class TenantScopeArgumentResolver(
    private val callerResolver: CallerArgumentResolver,
    private val tenantDirectory: TenantDirectory,
) : HandlerMethodArgumentResolver {
    override fun supportsParameter(parameter: MethodParameter): Boolean =
        parameter.parameterType == TenantScope::class.java

    override fun resolveArgument(
        parameter: MethodParameter,
        mavContainer: ModelAndViewContainer?,
        webRequest: NativeWebRequest,
        binderFactory: WebDataBinderFactory?,
    ): TenantScope {
        val caller = callerResolver.load(webRequest)
        if (caller.mustChangePassword) {
            throw PasswordChangeRequiredException()
        }
        val tenantId = tenantIdOrNotFound(pathVariable(webRequest, "tenantId"))
        val tenant = tenantDirectory.find(tenantId)
        if (tenant == null || !caller.canSee(tenantId)) {
            throw NotFoundException()
        }
        return TenantScope(tenant, caller)
    }

    private fun pathVariable(webRequest: NativeWebRequest, name: String): String {
        val variables = webRequest.getAttribute(
            HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE,
            RequestAttributes.SCOPE_REQUEST,
        ) as? Map<*, *>
        return variables?.get(name) as? String ?: throw NotFoundException()
    }
}

@Configuration
class CallerResolverConfig(
    private val callerResolver: CallerArgumentResolver,
    private val tenantScopeResolver: TenantScopeArgumentResolver,
) : WebMvcConfigurer {
    override fun addArgumentResolvers(resolvers: MutableList<HandlerMethodArgumentResolver>) {
        resolvers.add(callerResolver)
        resolvers.add(tenantScopeResolver)
    }
}
