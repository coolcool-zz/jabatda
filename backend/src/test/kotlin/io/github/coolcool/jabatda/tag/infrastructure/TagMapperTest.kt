package io.github.coolcool.jabatda.tag.infrastructure

import io.github.coolcool.jabatda.common.domain.TagId
import io.github.coolcool.jabatda.common.domain.TagTarget
import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.tag.domain.Tag
import io.github.coolcool.jabatda.tag.domain.TagColor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TagMapperTest {
    @Test
    fun `도메인 객체를 엔티티로 바꿨다가 되돌리면 모든 값이 그대로다`() {
        val tag = Tag.restore(TagId(11), TenantId("acme"), TagTarget.MEMBER, "개발팀", TagColor.GREEN)

        val restored = TagMapper.toDomain(TagMapper.toEntity(tag))

        assertEquals(TagId(11), restored.id)
        assertEquals(TenantId("acme"), restored.tenantId)
        assertEquals(TagTarget.MEMBER, restored.target)
        assertEquals("개발팀", restored.name)
        assertEquals(TagColor.GREEN, restored.color)
    }

    @Test
    fun `아직 저장하지 않은 태그의 엔티티에는 ID가 없다`() {
        assertNull(TagMapper.toEntity(Tag(TenantId("acme"), TagTarget.RESOURCE, "3층")).id)
    }
}
