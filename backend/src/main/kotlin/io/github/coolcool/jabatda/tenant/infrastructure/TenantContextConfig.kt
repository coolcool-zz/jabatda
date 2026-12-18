package io.github.coolcool.jabatda.tenant.infrastructure

import io.github.coolcool.jabatda.common.application.TenantDirectory
import io.github.coolcool.jabatda.common.application.TenantInfo
import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.tenant.domain.TenantRegistrar
import io.github.coolcool.jabatda.tenant.domain.TenantRepository
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

@Configuration
class TenantContextConfig {
    @Bean
    fun tenantRegistrar(tenantRepository: TenantRepository) = TenantRegistrar(tenantRepository)
}

/** 다른 컨텍스트가 tenant의 이름과 시간대를 읽는 창구. */
@Component
class TenantDirectoryAdapter(private val tenantRepository: TenantRepository) : TenantDirectory {
    @Transactional(readOnly = true)
    override fun find(id: TenantId): TenantInfo? =
        tenantRepository.findById(id)?.let { TenantInfo(it.id, it.name, it.timezone) }
}
