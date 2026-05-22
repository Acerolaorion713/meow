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

    fun existsCommunitySlug(slug: String): Boolean = communitiesMapper.countBySlug(slug) > 0

    fun existsCommunityName(name: String): Boolean = communitiesMapper.countByName(name) > 0
}
