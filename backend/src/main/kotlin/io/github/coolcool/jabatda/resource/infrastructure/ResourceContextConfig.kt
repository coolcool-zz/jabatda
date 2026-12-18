package io.github.coolcool.jabatda.resource.infrastructure

import io.github.coolcool.jabatda.resource.domain.ResourceRegistrar
import io.github.coolcool.jabatda.resource.domain.ResourceRepository
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class ResourceContextConfig {
    @Bean
    fun resourceRegistrar(resourceRepository: ResourceRepository) = ResourceRegistrar(resourceRepository)
}
