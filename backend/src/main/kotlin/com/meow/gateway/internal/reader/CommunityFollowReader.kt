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

    fun existsByUserIdAndCommunityId(userId: Long, communityId: Long): Boolean =
        communityFollowsMapper.existsByUserIdAndCommunityId(userId, communityId)

    fun followedCommunityIds(userId: Long, communityIds: Set<Long>): Set<Long> =
        if (communityIds.isEmpty()) emptySet() else communityFollowsMapper.findFollowedCommunityIds(userId, communityIds.toList()).toSet()

    fun listFollowedCommunityIds(userId: Long, offset: Int, limit: Int): List<Long> =
        communityFollowsMapper.listFollowedCommunityIds(userId, limit, offset)

    fun listFollowedCommunities(userId: Long, offset: Int, limit: Int): List<com.meow.record.entity.CommunityFollows> =
        communityFollowsMapper.listByUserId(userId, limit, offset)

    fun countFollowedCommunities(userId: Long): Long = communityFollowsMapper.countFollowedCommunities(userId)

    fun listFollowedCommunities(userId: Long, communityIds: List<Long>, offset: Int, limit: Int): List<com.meow.record.entity.CommunityFollows> =
        if (communityIds.isEmpty()) emptyList() else communityFollowsMapper.listByUserIdAndCommunityIds(userId, communityIds, limit, offset)

    fun countFollowedCommunities(userId: Long, communityIds: List<Long>): Long =
        if (communityIds.isEmpty()) 0 else communityFollowsMapper.countFollowedCommunitiesByCommunityIds(userId, communityIds)

    fun countAllFollowsForActiveCommunityIds(communityIds: List<Long>): Long =
        if (communityIds.isEmpty()) 0 else communityFollowsMapper.countByCommunityIds(communityIds).sumOf { it.followerCount }
}
