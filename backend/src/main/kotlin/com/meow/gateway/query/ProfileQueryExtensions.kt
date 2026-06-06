package com.meow.gateway.query

import com.meow.record.entity.Likes
import com.meow.record.entity.Saves
import com.meow.record.entity.UserFollows
import com.meow.record.entity.UserTutorialProgress

// --- Profile stats ---

data class CountProfileStatsQuery(val userId: Long)

data class ProfileStatsSnapshot(
    val learningCount: Long,
    val completedLearningCount: Long,
    val savedTutorialCount: Long,
    val likedTutorialCount: Long,
    val followingUserCount: Long,
    val followingCommunityCount: Long,
    val submissionCount: Long,
)

// --- Profile saves ---

data class ListProfileSavesQuery(
    val userId: Long,
    val sort: String?,
    val keyword: String?,
    val page: Int,
    val size: Int,
)

// --- Profile likes ---

data class ListProfileLikesQuery(
    val userId: Long,
    val keyword: String?,
    val page: Int,
    val size: Int,
)

// --- Profile following users ---

data class ListProfileFollowingUsersQuery(
    val userId: Long,
    val page: Int,
    val size: Int,
)

// --- Profile following communities ---

data class ListProfileFollowingCommunitiesQuery(
    val userId: Long,
    val page: Int,
    val size: Int,
)

// --- Profile learning ---

data class ListProfileLearningQuery(
    val userId: Long,
    val status: String?,
    val sort: String?,
    val keyword: String?,
    val page: Int,
    val size: Int,
)

// --- Profile submissions ---

data class ListProfileSubmissionsQuery(
    val userId: Long,
    val status: String?,
    val reviewStatus: String?,
    val sort: String?,
    val keyword: String?,
    val page: Int,
    val size: Int,
)

// --- Public profile ---

data class FindPublicProfileQuery(
    val userId: Long,
    val viewerUserId: Long?,
)

// --- Public tutorials ---

data class ListPublicTutorialsQuery(
    val userId: Long,
    val sort: String?,
    val keyword: String?,
    val page: Int,
    val size: Int,
)

// --- Extension functions ---

fun DataQuery.countProfileStats(query: CountProfileStatsQuery): ProfileStatsSnapshot {
    val savesCount = recordReader.countSavesByUserId(query.userId, null)
    val likesCount = recordReader.countLikesByUserId(query.userId, null)
    val followingUsersCount = recordReader.countFollowedUsersByFollowerUserId(query.userId)
    val followingCommunitiesCount = communityFollowReader.countFollowedCommunities(query.userId)
    val learningCount = recordReader.countProgressByUserId(query.userId, null, null)
    val completedLearningCount = recordReader.countProgressByUserId(query.userId, "COMPLETED", null)
    val submissionCount = workspaceReader.countAuthoringTutorials(query.userId, null, null, null)
    return ProfileStatsSnapshot(
        learningCount = learningCount,
        completedLearningCount = completedLearningCount,
        savedTutorialCount = savesCount,
        likedTutorialCount = likesCount,
        followingUserCount = followingUsersCount,
        followingCommunityCount = followingCommunitiesCount,
        submissionCount = submissionCount,
    )
}

// Helper: resolve tutorial IDs from keyword, or null if no keyword
private fun DataQuery.resolveKeywordTutorialIds(keyword: String?): List<Long>? {
    val kw = keyword?.takeIf { it.isNotBlank() } ?: return null
    val ids = workspaceReader.findTutorialIdsByKeyword(kw)
    return if (ids.isEmpty()) emptyList() else ids
}

fun DataQuery.listProfileSaves(query: ListProfileSavesQuery): PageResult<Saves> {
    val normalizedPage = query.page.coerceAtLeast(1)
    val normalizedSize = query.size.coerceIn(1, 50)
    val offset = (normalizedPage - 1) * normalizedSize
    val sort = query.sort ?: "CREATED_DESC"
    val tutorialIds = resolveKeywordTutorialIds(query.keyword)
    // If keyword matched nothing, return empty result
    if (tutorialIds != null && tutorialIds.isEmpty()) {
        return PageResult(normalizedPage, normalizedSize, 0, emptyList())
    }
    val items = recordReader.listSavesByUserId(query.userId, sort, tutorialIds, normalizedSize, offset)
    val total = recordReader.countSavesByUserId(query.userId, tutorialIds)
    return PageResult(normalizedPage, normalizedSize, total, items)
}

fun DataQuery.listProfileLikes(query: ListProfileLikesQuery): PageResult<Likes> {
    val normalizedPage = query.page.coerceAtLeast(1)
    val normalizedSize = query.size.coerceIn(1, 20)
    val offset = (normalizedPage - 1) * normalizedSize
    val tutorialIds = resolveKeywordTutorialIds(query.keyword)
    if (tutorialIds != null && tutorialIds.isEmpty()) {
        return PageResult(normalizedPage, normalizedSize, 0, emptyList())
    }
    val items = recordReader.listLikesByUserId(query.userId, tutorialIds, normalizedSize, offset)
    val total = recordReader.countLikesByUserId(query.userId, tutorialIds)
    return PageResult(normalizedPage, normalizedSize, total, items)
}

fun DataQuery.listProfileFollowingUsers(query: ListProfileFollowingUsersQuery): PageResult<UserFollows> {
    val normalizedPage = query.page.coerceAtLeast(1)
    val normalizedSize = query.size.coerceIn(1, 20)
    val offset = (normalizedPage - 1) * normalizedSize
    val items = recordReader.listFollowedUsersByFollowerUserId(query.userId, normalizedSize, offset)
    val total = recordReader.countFollowedUsersByFollowerUserId(query.userId)
    return PageResult(normalizedPage, normalizedSize, total, items)
}

fun DataQuery.listProfileFollowingCommunities(query: ListProfileFollowingCommunitiesQuery): PageResult<com.meow.record.entity.CommunityFollows> {
    val normalizedPage = query.page.coerceAtLeast(1)
    val normalizedSize = query.size.coerceIn(1, 20)
    val offset = (normalizedPage - 1) * normalizedSize
    val items = communityFollowReader.listFollowedCommunities(query.userId, offset, normalizedSize)
    val total = communityFollowReader.countFollowedCommunities(query.userId)
    return PageResult(normalizedPage, normalizedSize, total, items)
}

fun DataQuery.listProfileLearning(query: ListProfileLearningQuery): PageResult<UserTutorialProgress> {
    val normalizedPage = query.page.coerceAtLeast(1)
    val normalizedSize = query.size.coerceIn(1, 50)
    val offset = (normalizedPage - 1) * normalizedSize
    val tutorialIds = resolveKeywordTutorialIds(query.keyword)
    if (tutorialIds != null && tutorialIds.isEmpty()) {
        return PageResult(normalizedPage, normalizedSize, 0, emptyList())
    }
    val items = recordReader.listProgressByUserId(
        query.userId,
        query.status?.takeIf { it.isNotBlank() },
        query.sort?.takeIf { it.isNotBlank() },
        tutorialIds,
        normalizedSize,
        offset,
    )
    val total = recordReader.countProgressByUserId(
        query.userId,
        query.status?.takeIf { it.isNotBlank() },
        tutorialIds,
    )
    return PageResult(normalizedPage, normalizedSize, total, items)
}

fun DataQuery.listProfileSubmissions(query: ListProfileSubmissionsQuery): PageResult<com.meow.content.entity.Tutorials> {
    val normalizedPage = query.page.coerceAtLeast(1)
    val normalizedSize = query.size.coerceIn(1, 50)
    val offset = (normalizedPage - 1) * normalizedSize
    val sort = query.sort ?: "UPDATED_DESC"
    val tutorials = authoringReader.listProfileSubmissions(
        query.userId,
        query.status?.takeIf { it.isNotBlank() },
        query.reviewStatus?.takeIf { it.isNotBlank() },
        query.keyword?.takeIf { it.isNotBlank() },
        sort,
        normalizedSize,
        offset,
    )
    val total = workspaceReader.countAuthoringTutorials(
        query.userId,
        query.status?.takeIf { it.isNotBlank() },
        query.reviewStatus?.takeIf { it.isNotBlank() },
        query.keyword?.takeIf { it.isNotBlank() },
    )
    return PageResult(normalizedPage, normalizedSize, total, tutorials)
}

fun DataQuery.listPublicTutorials(query: ListPublicTutorialsQuery): PageResult<com.meow.content.entity.Tutorials> {
    val normalizedPage = query.page.coerceAtLeast(1)
    val normalizedSize = query.size.coerceIn(1, 50)
    val offset = (normalizedPage - 1) * normalizedSize
    val sort = query.sort ?: "PUBLISHED_DESC"
    val tutorials = workspaceReader.listPublishedTutorialsByAuthor(
        query.userId,
        query.keyword?.takeIf { it.isNotBlank() },
        sort,
        normalizedSize,
        offset,
    )
    val total = workspaceReader.countPublishedTutorialsByAuthor(
        query.userId,
        query.keyword?.takeIf { it.isNotBlank() },
    )
    return PageResult(normalizedPage, normalizedSize, total, tutorials)
}
