package io.github.coolcool.jabatda.tenant.infrastructure

import org.springframework.data.jpa.repository.JpaRepository

interface TenantJpaRepository : JpaRepository<TenantJpaEntity, String> {
    fun findAllByOrderByIdAsc(): List<TenantJpaEntity>
}
