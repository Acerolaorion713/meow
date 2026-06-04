package com.meow.gateway.query

import java.time.OffsetDateTime

enum class SearchType {
    ALL,
    TUTORIAL,
    USER,
    COMMUNITY,
}

enum class SearchSort {
    RELEVANCE,
    LATEST,
    HOT,
}

data class SearchQuery(
    val keyword: String,
    val type: SearchType,
    val sort: SearchSort,
    val page: Int,
    val size: Int,
    val viewerUserId: Long?,
)

data class SearchCounts(
    val tutorials: Long,
    val users: Long,
    val communities: Long,
)

data class SearchResultPage(
    val items: List<SearchResultSnapshot>,
    val total: Long,
    val counts: SearchCounts,
    val page: Int,
    val size: Int,
)

sealed class SearchResultSnapshot {
    abstract val score: Int
    abstract val matchedFields: List<String>
    abstract val sortAt: OffsetDateTime?
    abstract val id: Long
    abstract val hotScore: Long
}

data class TutorialSearchSnapshot(
    override val score: Int,
    override val matchedFields: List<String>,
    override val sortAt: OffsetDateTime?,
    override val id: Long,
    override val hotScore: Long,
    val title: String,
    val summary: String?,
    val coverUrl: String?,
    val durationMs: Long?,
    val publishedAt: OffsetDateTime?,
    val author: UserPublicProfileSummary,
    val communityId: Long,
    val communitySlug: String,
    val communityName: String,
    val likeCount: Long,
    val commentCount: Long,
    val saveCount: Long,
    val viewerStateAvailable: Boolean,
    val liked: Boolean,
    val saved: Boolean,
) : SearchResultSnapshot()

data class UserSearchSnapshot(
    override val score: Int,
    override val matchedFields: List<String>,
    override val sortAt: OffsetDateTime?,
    override val id: Long,
    override val hotScore: Long,
    val username: String,
    val nickname: String,
    val avatarUrl: String?,
    val level: Int,
    val publishedTutorialCount: Long,
    val followerCount: Long,
    val viewerStateAvailable: Boolean,
    val followed: Boolean,
    val self: Boolean,
) : SearchResultSnapshot()

data class CommunitySearchSnapshot(
    override val score: Int,
    override val matchedFields: List<String>,
    override val sortAt: OffsetDateTime?,
    override val id: Long,
    override val hotScore: Long,
    val slug: String,
    val name: String,
    val description: String?,
    val coverUrl: String?,
    val followerCount: Long,
    val tutorialCount: Long,
    val followed: Boolean,
    val createdAt: OffsetDateTime,
    val updatedAt: OffsetDateTime,
    val latestTutorialPublishedAt: OffsetDateTime?,
) : SearchResultSnapshot()

fun DataQuery.search(query: SearchQuery): SearchResultPage {
    val candidateLimit = query.page * query.size
    val authorMatches = if (query.type == SearchType.ALL || query.type == SearchType.TUTORIAL) {
        searchReader.searchActiveUserNicknameMatches(query.keyword)
    } else {
        emptyList()
    }
    val authorIds = authorMatches.map { it.id }.toSet()

    val tutorialTotal = if (query.type == SearchType.ALL || query.type == SearchType.TUTORIAL) {
        searchReader.countTutorialMatches(query.keyword, authorIds)
    } else {
        0
    }
    val userTotal = if (query.type == SearchType.ALL || query.type == SearchType.USER) {
        searchReader.countActiveUserMatches(query.keyword)
    } else {
        0
    }
    val communityTotal = if (query.type == SearchType.ALL || query.type == SearchType.COMMUNITY) {
        searchReader.countActiveCommunityMatches(query.keyword)
    } else {
        0
    }

    val tutorialItems = if (query.type == SearchType.ALL || query.type == SearchType.TUTORIAL) {
        toTutorialSnapshots(query, authorMatches.associateBy { it.id }, searchReader.searchTutorialCandidates(query.keyword, authorIds, candidateLimit))
    } else {
        emptyList()
    }
    val userItems = if (query.type == SearchType.ALL || query.type == SearchType.USER) {
        toUserSnapshots(query, searchReader.searchActiveUsers(query.keyword, candidateLimit))
    } else {
        emptyList()
    }
    val communityItems = if (query.type == SearchType.ALL || query.type == SearchType.COMMUNITY) {
        toCommunitySnapshots(query, searchReader.searchActiveCommunities(query.keyword, candidateLimit))
    } else {
        emptyList()
    }

    val sorted = (tutorialItems + userItems + communityItems).sortedWith(searchComparator(query.sort))
    val from = ((query.page - 1) * query.size).coerceAtMost(sorted.size)
    val items = sorted.drop(from).take(query.size)
    return SearchResultPage(
        items = items,
        total = tutorialTotal + userTotal + communityTotal,
        counts = SearchCounts(tutorialTotal, userTotal, communityTotal),
        page = query.page,
        size = query.size,
    )
}

private fun DataQuery.toTutorialSnapshots(
    query: SearchQuery,
    authorMatches: Map<Long, com.meow.gateway.internal.mapper.identity.SearchUserRow>,
    rows: List<com.meow.gateway.internal.mapper.content.SearchTutorialRow>,
): List<TutorialSearchSnapshot> {
    if (rows.isEmpty()) return emptyList()
    val tutorialIds = rows.map { it.tutorialId }.toSet()
    val authorIds = rows.map { it.authorUserId }.toSet()
    val authors = findUsersByIds(FindUsersByIdsQuery(authorIds))
    val engagement = countTutorialEngagement(CountTutorialEngagementQuery(tutorialIds))
    val viewer = query.viewerUserId?.let { findViewerTutorialState(FindViewerTutorialStateQuery(it, tutorialIds)) }
    return rows.map { row ->
        val author = authors[row.authorUserId]
        val authorNickname = author?.nickname ?: authorMatches[row.authorUserId]?.nickname.orEmpty()
        val matched = tutorialMatchedFields(row, authorNickname, query.keyword)
        val score = listOf(
            scorePrimary(row.title, query.keyword),
            scoreSecondary(row.summary, query.keyword, 40),
            scoreSecondary(authorNickname, query.keyword, 30),
            scoreSecondary(row.communityName, query.keyword, 30),
        ).max()
        val likeCount = engagement.likeCounts[row.tutorialId] ?: 0
        val saveCount = engagement.saveCounts[row.tutorialId] ?: 0
        val commentCount = engagement.commentCounts[row.tutorialId] ?: 0
        TutorialSearchSnapshot(
            score = score,
            matchedFields = matched,
            sortAt = row.publishedAt ?: row.createdAt,
            id = row.tutorialId,
            hotScore = likeCount * 5 + saveCount * 5 + commentCount * 3,
            title = row.title,
            summary = row.summary,
            coverUrl = row.coverUrl,
            durationMs = row.durationMs,
            publishedAt = row.publishedAt,
            author = UserPublicProfileSummary(
                userId = row.authorUserId,
                username = author?.username ?: "",
                nickname = author?.nickname ?: authorNickname.ifBlank { "Unknown" },
                avatarUrl = author?.avatarUrl ?: authorMatches[row.authorUserId]?.avatarUrl,
            ),
            communityId = row.communityId,
            communitySlug = row.communitySlug,
            communityName = row.communityName,
            likeCount = likeCount,
            commentCount = commentCount,
            saveCount = saveCount,
            viewerStateAvailable = query.viewerUserId != null,
            liked = viewer?.likedTutorialIds?.contains(row.tutorialId) ?: false,
            saved = viewer?.savedTutorialIds?.contains(row.tutorialId) ?: false,
        )
    }
}

private fun DataQuery.toUserSnapshots(
    query: SearchQuery,
    rows: List<com.meow.gateway.internal.mapper.identity.SearchUserRow>,
): List<UserSearchSnapshot> {
    if (rows.isEmpty()) return emptyList()
    val userIds = rows.map { it.id }.toSet()
    val followerCounts = countUserFollowers(CountUserFollowersQuery(userIds))
    val publishedTutorialCounts = searchReader.countPublishedTutorialsByAuthorIds(userIds)
    val followedIds = query.viewerUserId?.let { findViewerFollowState(FindViewerFollowStateQuery(it, userIds)) } ?: emptySet()
    return rows.map { row ->
        val matched = userMatchedFields(row, query.keyword)
        val publishedTutorialCount = publishedTutorialCounts[row.id] ?: 0
        val followerCount = followerCounts[row.id] ?: 0
        UserSearchSnapshot(
            score = maxOf(scoreSecondary(row.username, query.keyword, 30), scorePrimary(row.nickname, query.keyword)),
            matchedFields = matched,
            sortAt = row.createdAt?.atOffset(java.time.ZoneOffset.UTC) ?: java.time.OffsetDateTime.now(java.time.ZoneOffset.UTC),
            id = row.id,
            hotScore = followerCount * 5 + publishedTutorialCount * 3,
            username = row.username,
            nickname = row.nickname,
            avatarUrl = row.avatarUrl,
            level = row.level,
            publishedTutorialCount = publishedTutorialCount,
            followerCount = followerCount,
            viewerStateAvailable = query.viewerUserId != null,
            followed = followedIds.contains(row.id),
            self = query.viewerUserId == row.id,
        )
    }
}

private fun DataQuery.toCommunitySnapshots(
    query: SearchQuery,
    rows: List<com.meow.gateway.internal.mapper.content.SearchCommunityRow>,
): List<CommunitySearchSnapshot> {
    if (rows.isEmpty()) return emptyList()
    val communityIds = rows.map { it.id }.toSet()
    val followerCounts = communityFollowReader.countFollowersByCommunityIds(communityIds)
    val tutorialCounts = workspaceReader.countPublishedApprovedByCommunityIds(communityIds)
    val latestPublishedAt = workspaceReader.latestPublishedAtByCommunityIds(communityIds)
    val followedIds = query.viewerUserId?.let { communityFollowReader.followedCommunityIds(it, communityIds) } ?: emptySet()
    return rows.map { row ->
        val tutorialCount = tutorialCounts[row.id] ?: 0
        val followerCount = followerCounts[row.id] ?: 0
        CommunitySearchSnapshot(
            score = maxOf(
                scorePrimary(row.name, query.keyword),
                scoreSecondary(row.description, query.keyword, 40),
                scoreSecondary(row.slug, query.keyword, 30),
            ),
            matchedFields = communityMatchedFields(row, query.keyword),
            sortAt = row.createdAt,
            id = row.id,
            hotScore = followerCount * 5 + tutorialCount * 3,
            slug = row.slug,
            name = row.name,
            description = row.description,
            coverUrl = row.coverUrl,
            followerCount = followerCount,
            tutorialCount = tutorialCount,
            followed = followedIds.contains(row.id),
            createdAt = row.createdAt,
            updatedAt = row.updatedAt,
            latestTutorialPublishedAt = latestPublishedAt[row.id],
        )
    }
}

private fun searchComparator(sort: SearchSort): Comparator<SearchResultSnapshot> =
    when (sort) {
        SearchSort.RELEVANCE -> compareByDescending<SearchResultSnapshot> { it.score }
            .thenByDescending { it.hotScore }
            .thenByDescending { it.sortAt }
            .thenByDescending { it.id }
        SearchSort.LATEST -> compareByDescending<SearchResultSnapshot> { it.sortAt }
            .thenByDescending { it.score }
            .thenByDescending { it.id }
        SearchSort.HOT -> compareByDescending<SearchResultSnapshot> { it.hotScore }
            .thenByDescending { it.score }
            .thenByDescending { it.sortAt }
            .thenByDescending { it.id }
    }

private fun tutorialMatchedFields(row: com.meow.gateway.internal.mapper.content.SearchTutorialRow, authorNickname: String, keyword: String): List<String> =
    buildList {
        if (containsMatch(row.title, keyword)) add("TITLE")
        if (containsMatch(row.summary, keyword)) add("SUMMARY")
        if (containsMatch(authorNickname, keyword)) add("AUTHOR_NICKNAME")
        if (containsMatch(row.communityName, keyword)) add("COMMUNITY_NAME")
    }

private fun userMatchedFields(row: com.meow.gateway.internal.mapper.identity.SearchUserRow, keyword: String): List<String> =
    buildList {
        if (containsMatch(row.username, keyword)) add("USERNAME")
        if (containsMatch(row.nickname, keyword)) add("NICKNAME")
    }

private fun communityMatchedFields(row: com.meow.gateway.internal.mapper.content.SearchCommunityRow, keyword: String): List<String> =
    buildList {
        if (containsMatch(row.name, keyword)) add("COMMUNITY_NAME")
        if (containsMatch(row.slug, keyword)) add("COMMUNITY_SLUG")
        if (containsMatch(row.description, keyword)) add("COMMUNITY_DESCRIPTION")
    }

private fun scorePrimary(value: String?, keyword: String): Int =
    when {
        value == null -> 0
        value.equals(keyword, ignoreCase = true) -> 100
        value.startsWith(keyword, ignoreCase = true) -> 80
        value.contains(keyword, ignoreCase = true) -> 60
        else -> 0
    }

private fun scoreSecondary(value: String?, keyword: String, score: Int): Int =
    if (containsMatch(value, keyword)) score else 0

private fun containsMatch(value: String?, keyword: String): Boolean =
    value?.contains(keyword, ignoreCase = true) == true
