package com.meow.gateway.internal.assembler

import com.meow.content.entity.Communities
import com.meow.gateway.query.CommunityDetail
import com.meow.gateway.query.CommunitySummary
import org.springframework.stereotype.Component
import java.time.OffsetDateTime

@Component
class CommunityAssembler {
    fun toCommunitySummary(
        community: Communities,
        followerCount: Long,
        tutorialCount: Long,
        followed: Boolean,
        latestTutorialPublishedAt: OffsetDateTime?,
    ): CommunitySummary {
        val communityId = requireNotNull(community.id) { "community id is required" }
        val createdAt = requireNotNull(community.createdAt) { "community createdAt is required" }
        val updatedAt = requireNotNull(community.updatedAt) { "community updatedAt is required" }
        return CommunitySummary(
            id = communityId,
            name = community.name,
            slug = community.slug,
            description = community.description,
            coverUrl = community.coverUrl,
            status = "ACTIVE",
            followerCount = followerCount,
            tutorialCount = tutorialCount,
            followed = followed,
            createdAt = createdAt,
            updatedAt = updatedAt,
            latestTutorialPublishedAt = latestTutorialPublishedAt,
        )
    }

    fun toCommunityDetail(
        community: Communities,
        followerCount: Long,
        tutorialCount: Long,
        followed: Boolean,
        latestTutorialPublishedAt: OffsetDateTime?,
    ): CommunityDetail {
        val communityId = requireNotNull(community.id) { "community id is required" }
        val createdAt = requireNotNull(community.createdAt) { "community createdAt is required" }
        val updatedAt = requireNotNull(community.updatedAt) { "community updatedAt is required" }
        return CommunityDetail(
            id = communityId,
            name = community.name,
            slug = community.slug,
            description = community.description,
            coverUrl = community.coverUrl,
            status = "ACTIVE",
            followerCount = followerCount,
            tutorialCount = tutorialCount,
            followed = followed,
            createdAt = createdAt,
            updatedAt = updatedAt,
            latestTutorialPublishedAt = latestTutorialPublishedAt,
        )
    }
}
