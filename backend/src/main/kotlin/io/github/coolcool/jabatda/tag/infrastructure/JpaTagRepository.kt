package io.github.coolcool.jabatda.tag.infrastructure

import io.github.coolcool.jabatda.common.domain.TagId
import io.github.coolcool.jabatda.common.domain.TagTarget
import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.tag.domain.Tag
import io.github.coolcool.jabatda.tag.domain.TagRepository
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.findByIdOrNull
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository

interface TagJpaRepository : JpaRepository<TagJpaEntity, Long> {
    fun existsByTenantIdAndTargetAndName(tenantId: String, target: TagTarget, name: String): Boolean

    fun findAllByTenantIdAndTargetOrderByIdAsc(tenantId: String, target: TagTarget): List<TagJpaEntity>

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from TagJpaEntity t where t.tenantId = :tenantId")
    fun deleteAllByTenantId(@Param("tenantId") tenantId: String)
}

@Repository
class JpaTagRepository(private val jpa: TagJpaRepository) : TagRepository {
    override fun findById(id: TagId): Tag? = jpa.findByIdOrNull(id.value)?.let(TagMapper::toDomain)

    override fun existsByTenantIdAndTargetAndName(tenantId: TenantId, target: TagTarget, name: String): Boolean =
        jpa.existsByTenantIdAndTargetAndName(tenantId.value, target, name)

    override fun findAllByTenantIdAndTarget(tenantId: TenantId, target: TagTarget): List<Tag> =
        jpa.findAllByTenantIdAndTargetOrderByIdAsc(tenantId.value, target).map(TagMapper::toDomain)

    override fun findAllByIds(ids: Collection<TagId>): List<Tag> =
        jpa.findAllById(ids.map { it.value }).map(TagMapper::toDomain)

    override fun save(tag: Tag): Tag = TagMapper.toDomain(jpa.saveAndFlush(TagMapper.toEntity(tag)))

    override fun delete(tag: Tag) {
        jpa.deleteById(tag.id.value)
    }

    override fun deleteAllByTenantId(tenantId: TenantId) {
        jpa.deleteAllByTenantId(tenantId.value)
    }
}
