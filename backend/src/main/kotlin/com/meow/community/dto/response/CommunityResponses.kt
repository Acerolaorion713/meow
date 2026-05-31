package com.meow.community.dto.response

import com.meow.tutorial.dto.HomeAuthorDto
import com.meow.tutorial.dto.HomeViewerStateDto
import com.meow.tutorial.dto.ResourceRefDto
import com.meow.tutorial.dto.TutorialStatsDto
import java.time.OffsetDateTime

data class CommunityOverviewDto(
    val communityCount: Long,
    val tutorialCount: Long,
    val followCount: Long,
)

data class CommunitySummaryDto(
    val id: Long,
    val slug: String,
    val name: String,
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

typealias CommunityDetailDto = CommunitySummaryDto

data class CommunityFollowStateDto(
    val communityId: Long,
    val followed: Boolean,
    val followerCount: Long,
)

data class CommunityPageResponse(
    val items: List<CommunitySummaryDto>,
    val page: Int,
    val size: Int,
    val total: Long,
    val hasNext: Boolean,
)

data class CommunityTutorialDto(
    val id: Long,
    val title: String,
    val summary: String?,
    val cover: ResourceRefDto?,
    val durationMs: Long?,
    val publishedAt: String?,
    val author: HomeAuthorDto,
    val stats: TutorialStatsDto,
    val viewerState: HomeViewerStateDto?,
    val community: CommunityTutorialCommunityDto,
)

data class CommunityTutorialCommunityDto(
    val id: Long,
    val slug: String,
    val name: String,
)
