package com.meow.search.dto

import com.meow.tutorial.dto.HomeAuthorDto
import com.meow.tutorial.dto.HomeViewerStateDto
import com.meow.tutorial.dto.ResourceRefDto

data class SearchResponseDTO(
    val query: String,
    val type: String,
    val sort: String,
    val page: Int,
    val size: Int,
    val total: Long,
    val hasNext: Boolean,
    val items: List<SearchResultDTO>,
)

data class SearchResultDTO(
    val type: String,
    val score: Int,
    val matchedFields: List<String>,
    val tutorial: TutorialSearchDTO? = null,
    val user: UserSearchDTO? = null,
    val community: CommunitySearchDTO? = null,
)

data class TutorialSearchDTO(
    val id: Long,
    val title: String,
    val summary: String?,
    val cover: ResourceRefDto?,
    val durationMs: Long?,
    val publishedAt: String?,
    val author: HomeAuthorDto,
    val stats: TutorialSearchStatsDTO,
    val viewerState: HomeViewerStateDto?,
    val community: TutorialCommunityDTO,
)

data class TutorialSearchStatsDTO(
    val likeCount: Long,
    val commentCount: Long,
    val saveCount: Long,
)

data class TutorialCommunityDTO(
    val id: Long,
    val slug: String,
    val name: String,
)

data class UserSearchDTO(
    val id: Long,
    val username: String,
    val nickname: String,
    val avatarUrl: String?,
    val level: Int,
    val stats: UserSearchStatsDTO,
    val viewerState: UserSearchViewerStateDTO?,
)

data class UserSearchStatsDTO(
    val publishedTutorialCount: Long,
    val followerCount: Long,
)

data class UserSearchViewerStateDTO(
    val followed: Boolean,
    val self: Boolean,
)

data class CommunitySearchDTO(
    val id: Long,
    val slug: String,
    val name: String,
    val description: String?,
    val coverUrl: String?,
    val stats: CommunitySearchStatsDTO,
    val followed: Boolean,
    val createdAt: String,
    val updatedAt: String,
    val latestTutorialPublishedAt: String?,
)

data class CommunitySearchStatsDTO(
    val tutorialCount: Long,
    val followerCount: Long,
)
