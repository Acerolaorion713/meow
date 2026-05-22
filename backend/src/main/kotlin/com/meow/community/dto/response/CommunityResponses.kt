package com.meow.community.dto.response

import java.time.OffsetDateTime

data class CommunityCreatorSummaryResponse(
    val userId: Long,
    val username: String,
    val nickname: String,
    val avatarUrl: String?,
)

data class CommunitySummaryResponse(
    val communityId: Long,
    val name: String,
    val slug: String,
    val description: String?,
    val coverUrl: String?,
    val status: String,
    val createdBy: Long,
    val creator: CommunityCreatorSummaryResponse?,
    val followerCount: Long,
    val createdAt: OffsetDateTime,
    val updatedAt: OffsetDateTime,
)

data class CommunityDetailResponse(
    val communityId: Long,
    val name: String,
    val slug: String,
    val description: String?,
    val coverUrl: String?,
    val status: String,
    val createdBy: Long,
    val creator: CommunityCreatorSummaryResponse?,
    val followerCount: Long,
    val createdAt: OffsetDateTime,
    val updatedAt: OffsetDateTime,
)

data class CreateCommunityResponse(
    val communityId: Long,
)

data class CommunityPageResponse(
    val page: Int,
    val size: Int,
    val total: Long,
    val items: List<CommunitySummaryResponse>,
)
