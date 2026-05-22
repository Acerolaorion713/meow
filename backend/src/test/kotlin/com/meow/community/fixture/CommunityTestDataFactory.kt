package com.meow.community.fixture

import com.meow.gateway.internal.mapper.content.CommunitiesMapper
import com.meow.gateway.internal.mapper.content.CommunityMembersMapper
import com.meow.gateway.internal.mapper.record.CommunityFollowsMapper
import com.meow.content.entity.Communities
import com.meow.content.entity.CommunityMembers
import com.meow.record.entity.CommunityFollows
import org.springframework.stereotype.Component

@Component
class CommunityTestDataFactory(
    private val communitiesMapper: CommunitiesMapper,
    private val communityMembersMapper: CommunityMembersMapper,
    private val communityFollowsMapper: CommunityFollowsMapper,
) {
    fun createCommunity(name: String, slug: String, createdBy: Long, status: String = "ACTIVE"): Communities {
        val community = Communities(
            name = name,
            slug = slug,
            description = "$name desc",
            status = status,
            createdBy = createdBy,
        )
        communitiesMapper.insert(community)
        return community
    }

    fun addOwner(communityId: Long, userId: Long) {
        communityMembersMapper.insert(CommunityMembers(communityId = communityId, userId = userId, role = "OWNER", status = "ACTIVE"))
    }

    fun follow(communityId: Long, userId: Long) {
        communityFollowsMapper.insert(CommunityFollows(userId = userId, communityId = communityId))
    }
}
