package io.github.coolcool.jabatda.common.infrastructure

import jakarta.servlet.http.HttpServletResponse
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.annotation.Order
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.security.config.Customizer
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.web.AuthenticationEntryPoint
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.access.AccessDeniedHandler

/**
 * 어떤 요청이 로그인을 요구하는지 정한다. 세션을 쓰지 않고 요청마다 `Authorization: Bearer` 헤더의 접근 토큰을 확인한다.
 *
 * 여기서는 "로그인했는가"까지만 본다. 누가 무엇을 할 수 있는지(역할, 소속 tenant)는 도메인이 판단한다.
 *
 * CSRF 방어를 끈 이유: 접근 토큰은 쿠키가 아니라 헤더로 오므로 다른 사이트가 대신 보낼 수 없다.
 * 쿠키로 오는 것은 갱신 토큰뿐이고 `SameSite=Strict`라 다른 사이트에서 온 요청에는 붙지 않는다.
 */
@Configuration
class SecurityConfig {
    /**
     * 로그인 없이 쓰는 API. 접근 토큰을 아예 읽지 않는다.
     * 만료된 접근 토큰이 헤더에 남아 있어도 로그인과 토큰 갱신이 거절되지 않게 하기 위해서다.
     */
    @Bean
    @Order(1)
    fun publicApiFilterChain(http: HttpSecurity): SecurityFilterChain {
        http
            .securityMatcher("/api/auth/**", "/api/invitations/**")
            .csrf { it.disable() }
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .authorizeHttpRequests {
                it.requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/auth/refresh", "/api/auth/logout")
                    .permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/invitations/*").permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/invitations/*/accept").permitAll()
                    .anyRequest().denyAll()
            }
            .exceptionHandling { it.authenticationEntryPoint(notFound()).accessDeniedHandler(notFoundOnDenied()) }
        return http.build()
    }

    /** 나머지 API는 모두 유효한 접근 토큰이 있어야 한다. `/api` 밖의 주소는 열어 두지 않는다. */
    @Bean
    @Order(2)
    fun apiFilterChain(http: HttpSecurity): SecurityFilterChain {
        http
            .csrf { it.disable() }
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .authorizeHttpRequests {
                it.requestMatchers("/api/**").authenticated()
                    .anyRequest().denyAll()
            }
            .oauth2ResourceServer {
                it.jwt(Customizer.withDefaults())
                    .authenticationEntryPoint(unauthenticated())
                    .accessDeniedHandler(notFoundOnDenied())
            }
            .exceptionHandling {
                it.authenticationEntryPoint(unauthenticated()).accessDeniedHandler(notFoundOnDenied())
            }
        return http.build()
    }

    private fun unauthenticated() = AuthenticationEntryPoint { _, response, _ ->
        write(response, HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "로그인이 필요합니다.")
    }

    private fun notFound() = AuthenticationEntryPoint { _, response, _ ->
        write(response, HttpStatus.NOT_FOUND, "NOT_FOUND", "찾을 수 없습니다.")
    }

    /** 열어 두지 않은 주소는 있는지 없는지도 알려 주지 않는다. */
    private fun notFoundOnDenied() = AccessDeniedHandler { _, response, _ ->
        write(response, HttpStatus.NOT_FOUND, "NOT_FOUND", "찾을 수 없습니다.")
    }

    /** 오류 응답 모양(`{ code, message }`)은 `ApiExceptionHandler`가 만드는 것과 같다. 값이 고정된 글자라 직접 쓴다. */
    private fun write(response: HttpServletResponse, status: HttpStatus, code: String, message: String) {
        response.status = status.value()
        response.contentType = MediaType.APPLICATION_JSON_VALUE
        response.characterEncoding = Charsets.UTF_8.name()
        response.writer.write("""{"code":"$code","message":"$message"}""")
    }
}
