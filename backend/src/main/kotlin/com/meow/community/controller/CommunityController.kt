package com.meow.community.controller

import com.meow.common.api.ApiResponse
import com.meow.community.dto.request.CreateCommunityRequest
import com.meow.community.dto.response.CommunityDetailResponse
import com.meow.community.dto.response.CommunityPageResponse
import com.meow.community.dto.response.CreateCommunityResponse
import com.meow.community.service.CommunityService
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@Validated
@RestController
@RequestMapping("/api/communities")
class CommunityController(
    private val communityService: CommunityService,
) {
    @GetMapping
    fun listCommunities(
        @RequestParam(defaultValue = "1") @Min(1) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int,
    ): ApiResponse<CommunityPageResponse> = ApiResponse.success(communityService.listCommunities(page, size))

    @GetMapping("/{communityId}")
    fun getCommunityDetail(
        @PathVariable communityId: Long,
    ): ApiResponse<CommunityDetailResponse> = ApiResponse.success(communityService.getCommunityDetail(communityId))

    @PostMapping
    fun createCommunity(@Valid @RequestBody request: CreateCommunityRequest): ApiResponse<CreateCommunityResponse> =
        ApiResponse.success(communityService.createCommunity(request))

    @PostMapping("/{communityId}/follow")
    fun followCommunity(@PathVariable communityId: Long): ApiResponse<Void> {
        communityService.followCommunity(communityId)
        return ApiResponse.success("关注成功")
    }

    @DeleteMapping("/{communityId}/follow")
    fun unfollowCommunity(@PathVariable communityId: Long): ApiResponse<Void> {
        communityService.unfollowCommunity(communityId)
        return ApiResponse.success("取消关注成功")
    }
}
