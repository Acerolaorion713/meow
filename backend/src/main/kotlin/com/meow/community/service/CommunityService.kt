package com.meow.community.service

import com.meow.community.dto.request.CreateCommunityRequest
import com.meow.community.dto.response.CommunityDetailDto
import com.meow.community.dto.response.CommunityFollowStateDto
import com.meow.community.dto.response.CommunityOverviewDto
import com.meow.community.dto.response.CommunityPageResponse
import com.meow.community.dto.response.CommunityTutorialDto
import com.meow.tutorial.dto.PageResponse

interface CommunityService {
    fun getOverview(): CommunityOverviewDto
    fun listCommunities(view: String?, page: Int, size: Int): CommunityPageResponse
    fun getCommunityDetail(communityIdOrSlug: String): CommunityDetailDto
    fun listCommunityTutorials(communityIdOrSlug: String, page: Int, size: Int): PageResponse<CommunityTutorialDto>
    fun createCommunity(request: CreateCommunityRequest): CommunityDetailDto
    fun followCommunity(communityIdOrSlug: String): CommunityFollowStateDto
    fun unfollowCommunity(communityIdOrSlug: String): CommunityFollowStateDto
}
