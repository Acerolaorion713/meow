package com.meow.community.service

import com.meow.community.dto.request.CreateCommunityRequest
import com.meow.community.dto.response.CommunityDetailResponse
import com.meow.community.dto.response.CommunityPageResponse
import com.meow.community.dto.response.CreateCommunityResponse

interface CommunityService {
    fun listCommunities(page: Int, size: Int): CommunityPageResponse
    fun getCommunityDetail(communityId: Long): CommunityDetailResponse
    fun createCommunity(request: CreateCommunityRequest): CreateCommunityResponse
    fun followCommunity(communityId: Long)
    fun unfollowCommunity(communityId: Long)
}
