package com.meow.gateway.internal.reader

import com.meow.content.entity.Communities
import com.meow.gateway.internal.mapper.content.CommunitiesMapper
import org.springframework.stereotype.Component

@Component
class CommunityReader(
    private val communitiesMapper: CommunitiesMapper,
) {
    fun listCommunities(offset: Int, limit: Int): List<Communities> = communitiesMapper.listByCreatedAtDesc(limit = limit, offset = offset)

    fun countCommunities(): Long = communitiesMapper.countAll()

    fun findCommunityById(communityId: Long): Communities? = communitiesMapper.findById(communityId)

    fun listActiveByCreatedAtDesc(offset: Int, limit: Int): List<Communities> =
        communitiesMapper.listActiveByCreatedAtDesc(limit = limit, offset = offset)

    fun listActiveHot(offset: Int, limit: Int): List<Communities> =
        communitiesMapper.listActiveHot(limit = limit, offset = offset)

    fun countActive(): Long = communitiesMapper.countActive()

    fun findActiveByIdOrSlug(idOrSlug: String): Communities? =
        if (idOrSlug.all { it.isDigit() }) {
            idOrSlug.toLongOrNull()?.let { communitiesMapper.findActiveById(it) }
        } else {
            communitiesMapper.findActiveBySlug(idOrSlug)
        }

    fun listActiveByIds(communityIds: List<Long>): List<Communities> =
        if (communityIds.isEmpty()) emptyList() else communitiesMapper.listActiveByIds(communityIds)

    fun listActiveIds(): List<Long> = communitiesMapper.listActiveIds()

    fun existsCommunitySlug(slug: String): Boolean = communitiesMapper.countBySlug(slug) > 0

    fun existsCommunityName(name: String): Boolean = communitiesMapper.countByName(name) > 0
}
