package com.meow.gateway.query

import com.meow.record.entity.Likes
import com.meow.record.entity.Saves
import com.meow.record.entity.UserNote
import com.meow.record.entity.UserFollows
import com.meow.record.entity.UserTutorialProgress
import com.meow.record.entity.WatchHistory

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

data class ListProfileNotesQuery(
    val userId: Long,
    val keyword: String?,
    val page: Int,
    val size: Int,
)

data class ListProfileHistoryQuery(
    val userId: Long,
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
    val savedTutorialIds = publicProfileTutorialIds(recordReader.savedTutorialIdsByUserId(query.userId))
    val likedTutorialIds = publicProfileTutorialIds(recordReader.likedTutorialIdsByUserId(query.userId))
    val learningTutorialIds = publicProfileTutorialIds(recordReader.progressTutorialIdsByUserId(query.userId, null))
    val completedTutorialIds = publicProfileTutorialIds(recordReader.progressTutorialIdsByUserId(query.userId, "COMPLETED"))
    val savesCount = countRecords(savedTutorialIds) { recordReader.countSavesByUserId(query.userId, it) }
    val likesCount = countRecords(likedTutorialIds) { recordReader.countLikesByUserId(query.userId, it) }
    val followingUsersCount = recordReader.countFollowedUsersByFollowerUserId(query.userId)
    val followingCommunitiesCount = communityFollowReader.countFollowedCommunities(query.userId, communityReader.listActiveIds())
    val learningCount = countRecords(learningTutorialIds) { recordReader.countProgressByUserId(query.userId, null, it) }
    val completedLearningCount = countRecords(completedTutorialIds) { recordReader.countProgressByUserId(query.userId, "COMPLETED", it) }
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

private fun countRecords(tutorialIds: List<Long>, count: (List<Long>) -> Long): Long =
    if (tutorialIds.isEmpty()) 0 else count(tutorialIds)

private fun DataQuery.publicProfileTutorialIds(recordTutorialIds: List<Long>, keyword: String? = null): List<Long> {
    val distinctIds = recordTutorialIds.distinct()
    if (distinctIds.isEmpty()) return emptyList()
    val keywordIds = resolveKeywordTutorialIds(keyword) ?: distinctIds
    if (keywordIds.isEmpty()) return emptyList()
    val keywordIdSet = keywordIds.toSet()
    val candidateIds = distinctIds.filter { it in keywordIdSet }
    if (candidateIds.isEmpty()) return emptyList()
    val publicIds = workspaceReader.findTutorialsByIds(candidateIds.toSet()).values
        .asSequence()
        .filter { it.status == "PUBLISHED" && it.reviewStatus == "APPROVED" && it.deletedAt == null }
        .mapNotNull { it.id }
        .toSet()
    return candidateIds.filter { it in publicIds }
}

fun DataQuery.listProfileSaves(query: ListProfileSavesQuery): PageResult<Saves> {
    val normalizedPage = query.page.coerceAtLeast(1)
    val normalizedSize = query.size.coerceIn(1, 50)
    val offset = (normalizedPage - 1) * normalizedSize
    val sort = query.sort ?: "CREATED_DESC"
    val tutorialIds = publicProfileTutorialIds(recordReader.savedTutorialIdsByUserId(query.userId), query.keyword)
    if (tutorialIds.isEmpty()) {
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
    val tutorialIds = publicProfileTutorialIds(recordReader.likedTutorialIdsByUserId(query.userId), query.keyword)
    if (tutorialIds.isEmpty()) {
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
    val activeCommunityIds = communityReader.listActiveIds()
    val items = communityFollowReader.listFollowedCommunities(query.userId, activeCommunityIds, offset, normalizedSize)
    val total = communityFollowReader.countFollowedCommunities(query.userId, activeCommunityIds)
    return PageResult(normalizedPage, normalizedSize, total, items)
}

fun DataQuery.listProfileLearning(query: ListProfileLearningQuery): PageResult<UserTutorialProgress> {
    val normalizedPage = query.page.coerceAtLeast(1)
    val normalizedSize = query.size.coerceIn(1, 50)
    val offset = (normalizedPage - 1) * normalizedSize
    val status = query.status?.takeIf { it.isNotBlank() }
    val tutorialIds = publicProfileTutorialIds(recordReader.progressTutorialIdsByUserId(query.userId, status), query.keyword)
    if (tutorialIds.isEmpty()) {
        return PageResult(normalizedPage, normalizedSize, 0, emptyList())
    }
    val items = recordReader.listProgressByUserId(
        query.userId,
        status,
        query.sort?.takeIf { it.isNotBlank() },
        tutorialIds,
        normalizedSize,
        offset,
    )
    val total = recordReader.countProgressByUserId(
        query.userId,
        status,
        tutorialIds,
    )
    return PageResult(normalizedPage, normalizedSize, total, items)
}

fun DataQuery.listProfileNotes(query: ListProfileNotesQuery): PageResult<UserNote> {
    val normalizedPage = query.page.coerceAtLeast(1)
    val normalizedSize = query.size.coerceIn(1, 50)
    val offset = (normalizedPage - 1) * normalizedSize
    val tutorialIds = publicProfileTutorialIds(recordReader.noteTutorialIdsByUserId(query.userId), query.keyword)
    if (tutorialIds.isEmpty()) {
        return PageResult(normalizedPage, normalizedSize, 0, emptyList())
    }
    val items = recordReader.listNotesByUserId(query.userId, tutorialIds, normalizedSize, offset)
    val total = recordReader.countNotesByUserId(query.userId, tutorialIds)
    return PageResult(normalizedPage, normalizedSize, total, items)
}

fun DataQuery.listProfileHistory(query: ListProfileHistoryQuery): PageResult<WatchHistory> {
    val normalizedPage = query.page.coerceAtLeast(1)
    val normalizedSize = query.size.coerceIn(1, 50)
    val offset = (normalizedPage - 1) * normalizedSize
    val tutorialIds = publicProfileTutorialIds(recordReader.historyTutorialIdsByUserId(query.userId), query.keyword)
    if (tutorialIds.isEmpty()) {
        return PageResult(normalizedPage, normalizedSize, 0, emptyList())
    }
    val items = recordReader.listHistoryByUserId(query.userId, tutorialIds, normalizedSize, offset)
    val total = recordReader.countHistoryByUserId(query.userId, tutorialIds)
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
