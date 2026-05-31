package com.meow.community.controller

import com.meow.common.api.ApiResponse
import com.meow.community.dto.request.CreateCommunityRequest
import com.meow.community.dto.response.CommunityDetailDto
import com.meow.community.dto.response.CommunityFollowStateDto
import com.meow.community.dto.response.CommunityOverviewDto
import com.meow.community.dto.response.CommunityPageResponse
import com.meow.community.dto.response.CommunityTutorialDto
import com.meow.community.service.CommunityService
import com.meow.tutorial.dto.PageResponse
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
    @GetMapping("/overview")
    fun getOverview(): ApiResponse<CommunityOverviewDto> = ApiResponse.success(communityService.getOverview())

    @GetMapping
    fun listCommunities(
        @RequestParam(defaultValue = "ALL") view: String?,
        @RequestParam(defaultValue = "1") @Min(1) page: Int,
        @RequestParam(defaultValue = "24") @Min(1) @Max(100) size: Int,
    ): ApiResponse<CommunityPageResponse> = ApiResponse.success(communityService.listCommunities(view, page, size))

    @GetMapping("/{communityIdOrSlug}")
    fun getCommunityDetail(
        @PathVariable communityIdOrSlug: String,
    ): ApiResponse<CommunityDetailDto> = ApiResponse.success(communityService.getCommunityDetail(communityIdOrSlug))

    @GetMapping("/{communityIdOrSlug}/tutorials")
    fun listCommunityTutorials(
        @PathVariable communityIdOrSlug: String,
        @RequestParam(defaultValue = "1") @Min(1) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int,
    ): ApiResponse<PageResponse<CommunityTutorialDto>> =
        ApiResponse.success(communityService.listCommunityTutorials(communityIdOrSlug, page, size))

    @PostMapping
    fun createCommunity(@Valid @RequestBody request: CreateCommunityRequest): ApiResponse<CommunityDetailDto> =
        ApiResponse.success(communityService.createCommunity(request))

    @PostMapping("/{communityIdOrSlug}/follow")
    fun followCommunity(@PathVariable communityIdOrSlug: String): ApiResponse<CommunityFollowStateDto> =
        ApiResponse.success(communityService.followCommunity(communityIdOrSlug))

    @DeleteMapping("/{communityIdOrSlug}/follow")
    fun unfollowCommunity(@PathVariable communityIdOrSlug: String): ApiResponse<CommunityFollowStateDto> =
        ApiResponse.success(communityService.unfollowCommunity(communityIdOrSlug))
}
