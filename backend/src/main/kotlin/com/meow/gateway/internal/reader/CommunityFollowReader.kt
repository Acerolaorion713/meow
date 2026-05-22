package com.meow.gateway.internal.reader

import com.meow.gateway.internal.mapper.record.CommunityFollowsMapper
import org.springframework.stereotype.Component

@Component
class CommunityFollowReader(
    private val communityFollowsMapper: CommunityFollowsMapper,
) {
    fun countFollowersByCommunityId(communityId: Long): Long = communityFollowsMapper.countByCommunityId(communityId)

    fun countFollowersByCommunityIds(communityIds: Set<Long>): Map<Long, Long> {
        if (communityIds.isEmpty()) return emptyMap()
        return communityFollowsMapper.countByCommunityIds(communityIds.toList()).associate { it.communityId to it.followerCount }
    }
}
