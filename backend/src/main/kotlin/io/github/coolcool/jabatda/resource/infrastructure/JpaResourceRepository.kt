package io.github.coolcool.jabatda.resource.infrastructure

import io.github.coolcool.jabatda.common.domain.ResourceId
import io.github.coolcool.jabatda.common.domain.TagId
import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.resource.domain.Resource
import io.github.coolcool.jabatda.resource.domain.ResourceRepository
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.findByIdOrNull
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository

interface ResourceJpaRepository : JpaRepository<ResourceJpaEntity, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from ResourceJpaEntity r where r.id = :id")
    fun findByIdForUpdate(@Param("id") id: Long): ResourceJpaEntity?

    fun findAllByTenantIdOrderByDisplayOrderAscIdAsc(tenantId: String): List<ResourceJpaEntity>

    @Query("select max(r.displayOrder) from ResourceJpaEntity r where r.tenantId = :tenantId")
    fun findMaxDisplayOrder(@Param("tenantId") tenantId: String): Int?

    fun countByTenantId(tenantId: String): Long

    @Query("select r from ResourceJpaEntity r where :tagId member of r.tagIds")
    fun findAllByTagId(@Param("tagId") tagId: Long): List<ResourceJpaEntity>
}

@Repository
class JpaResourceRepository(private val jpa: ResourceJpaRepository) : ResourceRepository {
    override fun findById(id: ResourceId): Resource? = jpa.findByIdOrNull(id.value)?.let(ResourceMapper::toDomain)

    override fun findByIdForUpdate(id: ResourceId): Resource? =
        jpa.findByIdForUpdate(id.value)?.let(ResourceMapper::toDomain)

    override fun findMaxDisplayOrder(tenantId: TenantId): Int? = jpa.findMaxDisplayOrder(tenantId.value)

    override fun countByTenantId(tenantId: TenantId): Long = jpa.countByTenantId(tenantId.value)

    override fun findAllByTenantId(tenantId: TenantId): List<Resource> =
        jpa.findAllByTenantIdOrderByDisplayOrderAscIdAsc(tenantId.value).map(ResourceMapper::toDomain)

    override fun findAllByTagId(tagId: TagId): List<Resource> =
        jpa.findAllByTagId(tagId.value).map(ResourceMapper::toDomain)

    override fun save(resource: Resource): Resource =
        ResourceMapper.toDomain(jpa.saveAndFlush(ResourceMapper.toEntity(resource)))

    override fun delete(resource: Resource) {
        jpa.deleteById(resource.id.value)
    }

    /** 태그 연결(`resource_tag`)도 함께 지워야 하므로 한 건씩 지운다. */
    override fun deleteAllByTenantId(tenantId: TenantId) {
        jpa.deleteAll(jpa.findAllByTenantIdOrderByDisplayOrderAscIdAsc(tenantId.value))
    }
}
