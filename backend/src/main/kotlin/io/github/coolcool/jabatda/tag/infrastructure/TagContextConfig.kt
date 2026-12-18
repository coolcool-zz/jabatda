package io.github.coolcool.jabatda.tag.infrastructure

import io.github.coolcool.jabatda.common.application.TagRefFinder
import io.github.coolcool.jabatda.common.domain.TagId
import io.github.coolcool.jabatda.common.domain.TagNotAttachableException
import io.github.coolcool.jabatda.common.domain.TagRef
import io.github.coolcool.jabatda.tag.domain.TagRegistrar
import io.github.coolcool.jabatda.tag.domain.TagRepository
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.stereotype.Component

@Configuration
class TagContextConfig {
    @Bean
    fun tagRegistrar(tagRepository: TagRepository) = TagRegistrar(tagRepository)
}

/** 태그를 붙이는 쪽(자원, 구성원)이 붙이려는 태그를 읽는 창구. */
@Component
class TagRefFinderAdapter(private val tagRepository: TagRepository) : TagRefFinder {
    override fun findAll(ids: Collection<TagId>): List<TagRef> {
        val distinctIds = ids.toSet()
        val tags = tagRepository.findAllByIds(distinctIds)
        if (tags.size != distinctIds.size) {
            throw TagNotAttachableException("없는 태그는 붙일 수 없다.")
        }
        return tags.map { it.toRef() }
    }
}
