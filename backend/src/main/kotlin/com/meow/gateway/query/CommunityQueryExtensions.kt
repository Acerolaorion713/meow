package com.meow.gateway.query

import java.time.OffsetDateTime

enum class CommunityListView {
    ALL,
    HOT,
    LATEST,
    FOLLOWED,
}

class ListCommunitiesQuery(
    val view: CommunityListView = CommunityListView.ALL,
    val page: Int,
    val size: Int,
    val viewerUserId: Long? = null,
)

class FindCommunityDetailQuery(
    val idOrSlug: String,
    val viewerUserId: Long? = null,
)

class FindCommunityOverviewQuery(
    val viewerUserId: Long? = null,
)

class ListCommunityTutorialsQuery(
    val idOrSlug: String,
    val page: Int,
    val size: Int,
    val viewerUserId: Long? = null,
)

class FindCommunityStateQuery(
    val idOrSlug: String,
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
    val id: Long,
    val name: String,
    val slug: String,
    val description: String?,
    val coverUrl: String?,
    val status: String,
    val followerCount: Long,
    val tutorialCount: Long,
    val followed: Boolean,
    val createdAt: OffsetDateTime,
    val updatedAt: OffsetDateTime,
    val latestTutorialPublishedAt: OffsetDateTime?,
)

data class CommunityDetail(
    val id: Long,
    val name: String,
    val slug: String,
    val description: String?,
    val coverUrl: String?,
    val status: String,
    val followerCount: Long,
    val tutorialCount: Long,
    val followed: Boolean,
    val createdAt: OffsetDateTime,
    val updatedAt: OffsetDateTime,
    val latestTutorialPublishedAt: OffsetDateTime?,
)

data class CommunityOverview(
    val communityCount: Long,
    val tutorialCount: Long,
    val followCount: Long,
)

data class CommunityTutorial(
    val id: Long,
    val title: String,
    val summary: String?,
    val coverUrl: String?,
    val authorUserId: Long,
    val publishedAt: OffsetDateTime?,
    val durationMs: Long?,
    val communityId: Long,
    val communitySlug: String,
    val communityName: String,
)

data class CommunityStateSnapshot(
    val communityId: Long,
    val status: String,
)

fun DataQuery.listCommunities(query: ListCommunitiesQuery): PageResult<CommunitySummary> {
    val normalizedPage = query.page.coerceAtLeast(1)
    val normalizedSize = query.size.coerceIn(1, 100)
    val offset = (normalizedPage - 1) * normalizedSize
    val communities = when (query.view) {
        CommunityListView.ALL,
        CommunityListView.LATEST,
        -> communityReader.listActiveByCreatedAtDesc(offset = offset, limit = normalizedSize)
        CommunityListView.HOT -> listHotCommunities(offset = offset, limit = normalizedSize)
        CommunityListView.FOLLOWED -> listFollowedActiveCommunities(query.viewerUserId!!, offset, normalizedSize)
    }
    val total = when (query.view) {
        CommunityListView.FOLLOWED -> communityFollowReader.followedCommunityIds(query.viewerUserId!!, communityReader.listActiveIds().toSet()).size.toLong()
        else -> communityReader.countActive()
    }
    if (communities.isEmpty()) {
        return PageResult(page = normalizedPage, size = normalizedSize, total = total, items = emptyList())
    }

    val communityIds = communities.mapNotNull { it.id }.toSet()
    val followerCountMap = communityFollowReader.countFollowersByCommunityIds(communityIds)
    val tutorialCountMap = workspaceReader.countPublishedApprovedByCommunityIds(communityIds)
    val latestPublishedAtMap = workspaceReader.latestPublishedAtByCommunityIds(communityIds)
    val followedIds = query.viewerUserId?.let { communityFollowReader.followedCommunityIds(it, communityIds) } ?: emptySet()

    val items = communities.map {
        communityAssembler.toCommunitySummary(
            community = it,
            followerCount = followerCountMap[it.id] ?: 0L,
            tutorialCount = tutorialCountMap[it.id] ?: 0L,
            followed = followedIds.contains(it.id),
            latestTutorialPublishedAt = latestPublishedAtMap[it.id],
        )
    }
    return PageResult(page = normalizedPage, size = normalizedSize, total = total, items = items)
}

private fun DataQuery.listHotCommunities(offset: Int, limit: Int) =
    communityReader.listActiveIds()
        .let { activeIds -> communityReader.listActiveByIds(activeIds) }
        .let { communities ->
            val communityIds = communities.mapNotNull { it.id }.toSet()
            val followerCountMap = communityFollowReader.countFollowersByCommunityIds(communityIds)
            val tutorialCountMap = workspaceReader.countPublishedApprovedByCommunityIds(communityIds)
            val latestPublishedAtMap = workspaceReader.latestPublishedAtByCommunityIds(communityIds)
            communities.sortedWith(
                compareByDescending<com.meow.content.entity.Communities> { followerCountMap[it.id] ?: 0L }
                    .thenByDescending { tutorialCountMap[it.id] ?: 0L }
                    .thenByDescending { latestPublishedAtMap[it.id] }
                    .thenByDescending { it.createdAt }
                    .thenByDescending { it.id },
            )
        }
        .drop(offset)
        .take(limit)

private fun DataQuery.listFollowedActiveCommunities(userId: Long, offset: Int, limit: Int) =
    communityReader.listActiveIds()
        .let { activeIds ->
            val followedIds = communityFollowReader.followedCommunityIds(userId, activeIds.toSet()).toList()
            communityReader.listActiveByIds(followedIds)
                .sortedBy { followedIds.indexOf(requireNotNull(it.id)) }
        }
        .drop(offset)
        .take(limit)

fun DataQuery.findCommunityDetail(query: FindCommunityDetailQuery): CommunityDetail? {
    val community = communityReader.findActiveByIdOrSlug(query.idOrSlug) ?: return null
    val communityId = community.id ?: return null
    val tutorialCounts = workspaceReader.countPublishedApprovedByCommunityIds(setOf(communityId))
    val latestPublishedAt = workspaceReader.latestPublishedAtByCommunityIds(setOf(communityId))
    return communityAssembler.toCommunityDetail(
        community = community,
        followerCount = communityFollowReader.countFollowersByCommunityId(communityId),
        tutorialCount = tutorialCounts[communityId] ?: 0L,
        followed = query.viewerUserId?.let { communityFollowReader.existsByUserIdAndCommunityId(it, communityId) } ?: false,
        latestTutorialPublishedAt = latestPublishedAt[communityId],
    )
}

fun DataQuery.findCommunityOverview(query: FindCommunityOverviewQuery): CommunityOverview =
    CommunityOverview(
        communityCount = communityReader.countActive(),
        tutorialCount = workspaceReader.countPublishedApprovedAllActiveCommunities(),
        followCount = communityFollowReader.countAllFollowsForActiveCommunityIds(communityReader.listActiveIds()),
    )

fun DataQuery.listCommunityTutorials(query: ListCommunityTutorialsQuery): PageResult<CommunityTutorial>? {
    val community = communityReader.findActiveByIdOrSlug(query.idOrSlug) ?: return null
    val communityId = community.id ?: return null
    val normalizedPage = query.page.coerceAtLeast(1)
    val normalizedSize = query.size.coerceIn(1, 100)
    val offset = (normalizedPage - 1) * normalizedSize
    val items = workspaceReader.listCommunityTutorials(community, offset, normalizedSize)
    val total = workspaceReader.countCommunityTutorials(communityId)
    return PageResult(normalizedPage, normalizedSize, total, items)
}

fun DataQuery.findCommunityState(query: FindCommunityStateQuery): CommunityStateSnapshot? {
    val community = communityReader.findActiveByIdOrSlug(query.idOrSlug) ?: return null
    val communityId = community.id ?: return null
    return CommunityStateSnapshot(communityId = communityId, status = community.status)
}

fun DataQuery.existsCommunitySlug(slug: String): Boolean = communityReader.existsCommunitySlug(slug)

fun DataQuery.existsCommunityName(name: String): Boolean = communityReader.existsCommunityName(name)
