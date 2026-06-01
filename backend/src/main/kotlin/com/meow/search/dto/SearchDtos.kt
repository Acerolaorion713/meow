package com.meow.search.dto

import com.meow.community.dto.response.CommunitySummaryDto
import com.meow.tutorial.dto.HomeAuthorDto
import com.meow.tutorial.dto.HomeViewerStateDto
import com.meow.tutorial.dto.ResourceRefDto
import com.meow.tutorial.dto.TutorialStatsDto

data class SearchResponseDTO(
    val query: String,
    val type: String,
    val sort: String,
    val page: Int,
    val size: Int,
    val total: Long,
    val hasNext: Boolean,
    val items: List<SearchResultDTO>,
    val counts: SearchCountsDTO,
)

data class SearchCountsDTO(
    val tutorials: Long,
    val users: Long,
    val communities: Long,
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
    val stats: TutorialStatsDto,
    val viewerState: HomeViewerStateDto?,
    val community: TutorialCommunityDTO,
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
    val followerCount: Long,
    val followed: Boolean,
    val self: Boolean,
)

typealias CommunitySearchDTO = CommunitySummaryDto
