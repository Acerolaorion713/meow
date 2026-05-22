package com.meow.gateway.internal.assembler

import com.meow.content.entity.Communities
import com.meow.gateway.query.CommunityDetail
import com.meow.gateway.query.CommunitySummary
import com.meow.gateway.query.UserAccountSnapshot
import com.meow.gateway.query.UserPublicProfileSummary
import org.springframework.stereotype.Component

@Component
class CommunityAssembler {
    fun toCommunitySummary(
        community: Communities,
        creator: UserAccountSnapshot?,
        followerCount: Long,
    ): CommunitySummary {
        val communityId = requireNotNull(community.id) { "community id is required" }
        val createdAt = requireNotNull(community.createdAt) { "community createdAt is required" }
        val updatedAt = requireNotNull(community.updatedAt) { "community updatedAt is required" }
        return CommunitySummary(
            communityId = communityId,
            name = community.name,
            slug = community.slug,
            description = community.description,
            coverUrl = community.coverUrl,
            status = community.status,
            createdBy = community.createdBy,
            creator = creator?.toPublicProfileSummary(),
            followerCount = followerCount,
            createdAt = createdAt,
            updatedAt = updatedAt,
        )
    }

    fun toCommunityDetail(
        community: Communities,
        creator: UserAccountSnapshot?,
        followerCount: Long,
    ): CommunityDetail {
        val communityId = requireNotNull(community.id) { "community id is required" }
        val createdAt = requireNotNull(community.createdAt) { "community createdAt is required" }
        val updatedAt = requireNotNull(community.updatedAt) { "community updatedAt is required" }
        return CommunityDetail(
            communityId = communityId,
            name = community.name,
            slug = community.slug,
            description = community.description,
            coverUrl = community.coverUrl,
            status = community.status,
            createdBy = community.createdBy,
            creator = creator?.toPublicProfileSummary(),
            followerCount = followerCount,
            createdAt = createdAt,
            updatedAt = updatedAt,
        )
    }

    private fun UserAccountSnapshot.toPublicProfileSummary(): UserPublicProfileSummary = UserPublicProfileSummary(
        userId = userId,
        username = username,
        nickname = nickname,
        avatarUrl = avatarUrl,
    )
}
