package com.meow.gateway.query

import java.time.OffsetDateTime

class ListCommunitiesQuery(
    val page: Int,
    val size: Int,
)

class FindCommunityDetailQuery(
    val communityId: Long,
)

class FindCommunityStateQuery(
    val communityId: Long,
)

data class PageResult<T>(
    val page: Int,
    val size: Int,
    val total: Long,
    val items: List<T>,
)

data class UserPublicProfileSummary(
    val userId: Long,
    val username: String,
    val nickname: String,
    val avatarUrl: String?,
)

data class CommunitySummary(
    val communityId: Long,
    val name: String,
    val slug: String,
    val description: String?,
    val coverUrl: String?,
    val status: String,
    val createdBy: Long,
    val creator: UserPublicProfileSummary?,
    val followerCount: Long,
    val createdAt: OffsetDateTime,
    val updatedAt: OffsetDateTime,
)

data class CommunityDetail(
    val communityId: Long,
    val name: String,
    val slug: String,
    val description: String?,
    val coverUrl: String?,
    val status: String,
    val createdBy: Long,
    val creator: UserPublicProfileSummary?,
    val followerCount: Long,
    val createdAt: OffsetDateTime,
    val updatedAt: OffsetDateTime,
)

data class CommunityStateSnapshot(
    val communityId: Long,
    val status: String,
)

fun DataQuery.listCommunities(query: ListCommunitiesQuery): PageResult<CommunitySummary> {
    val normalizedPage = query.page.coerceAtLeast(1)
    val normalizedSize = query.size.coerceIn(1, 100)
    val offset = (normalizedPage - 1) * normalizedSize
    val communities = communityReader.listCommunities(offset = offset, limit = normalizedSize)
    val total = communityReader.countCommunities()
    if (communities.isEmpty()) {
        return PageResult(page = normalizedPage, size = normalizedSize, total = total, items = emptyList())
    }

    val creatorIds = communities.map { it.createdBy }.toSet()
    val communityIds = communities.mapNotNull { it.id }.toSet()
    val creatorMap = identityReader.findUsersByIds(creatorIds)
    val followerCountMap = communityFollowReader.countFollowersByCommunityIds(communityIds)

    val items = communities.map {
        communityAssembler.toCommunitySummary(
            community = it,
            creator = creatorMap[it.createdBy],
            followerCount = followerCountMap[it.id] ?: 0L,
        )
    }
    return PageResult(page = normalizedPage, size = normalizedSize, total = total, items = items)
}

fun DataQuery.findCommunityDetail(query: FindCommunityDetailQuery): CommunityDetail? {
    val community = communityReader.findCommunityById(query.communityId) ?: return null
    val creator = identityReader.findUserById(community.createdBy)
    val followerCount = communityFollowReader.countFollowersByCommunityId(query.communityId)
    return communityAssembler.toCommunityDetail(community, creator, followerCount)
}

fun DataQuery.findCommunityState(query: FindCommunityStateQuery): CommunityStateSnapshot? {
    val community = communityReader.findCommunityById(query.communityId) ?: return null
    val communityId = community.id ?: return null
    return CommunityStateSnapshot(communityId = communityId, status = community.status)
}

fun DataQuery.existsCommunitySlug(slug: String): Boolean = communityReader.existsCommunitySlug(slug)

fun DataQuery.existsCommunityName(name: String): Boolean = communityReader.existsCommunityName(name)
