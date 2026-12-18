package io.github.coolcool.jabatda.tenant.infrastructure

import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.tenant.domain.Tenant
import io.github.coolcool.jabatda.tenant.domain.TenantRepository
import jakarta.persistence.EntityManager
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Repository

@Repository
class JpaTenantRepository(
    private val jpa: TenantJpaRepository,
    private val entityManager: EntityManager,
) : TenantRepository {
    override fun findById(id: TenantId): Tenant? = jpa.findByIdOrNull(id.value)?.let(TenantMapper::toDomain)

    override fun existsById(id: TenantId): Boolean = jpa.existsById(id.value)

    override fun findAll(): List<Tenant> = jpa.findAllByOrderByIdAsc().map(TenantMapper::toDomain)

    /**
     * tenant의 ID는 사람이 정하므로 ID만 보고는 새 tenant인지 알 수 없다.
     * 이미 있으면 이름을 고치고, 없으면 새 행을 넣는다. 새 행은 `persist`로 넣어서,
     * 같은 ID의 tenant가 동시에 만들어지면 나중 것이 기본 키 제약에 걸려 실패하게 한다.
     * (`merge`로 넣으면 나중 것이 먼저 만들어진 tenant를 덮어쓴다)
     */
    override fun save(tenant: Tenant): Tenant {
        val existing = jpa.findByIdOrNull(tenant.id.value)
        if (existing == null) {
            entityManager.persist(TenantMapper.toEntity(tenant))
            entityManager.flush()
        } else {
            existing.name = tenant.name
        }
        return tenant
    }

    override fun delete(tenant: Tenant) {
        jpa.deleteById(tenant.id.value)
    }
}
