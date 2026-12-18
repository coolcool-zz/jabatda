package io.github.coolcool.jabatda.common.infrastructure

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.time.Clock

@Configuration
class ClockConfig {
    /** 현재 시각을 읽는 곳. 도메인과 애플리케이션 서비스는 이 시계로만 "지금"을 안다. */
    @Bean
    fun clock(): Clock = Clock.systemUTC()
}
