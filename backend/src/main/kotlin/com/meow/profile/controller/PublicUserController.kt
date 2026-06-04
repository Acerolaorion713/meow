package com.meow.profile.controller

import com.meow.common.api.ApiResponse
import com.meow.profile.dto.ProfileDtos
import com.meow.profile.service.ProfileService
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@Validated
@RestController
@RequestMapping("/api/users")
class PublicUserController(
    private val profileService: ProfileService,
) {
    @GetMapping("/{userId}")
    fun getPublicProfile(@PathVariable userId: Long): ApiResponse<ProfileDtos.PublicProfileResponse> =
        ApiResponse.success(profileService.getPublicProfile(userId))

    @GetMapping("/{userId}/tutorials")
    fun listPublicTutorials(
        @PathVariable userId: Long,
        @RequestParam(defaultValue = "1") page: Int,
        @RequestParam(defaultValue = "20") size: Int,
        @RequestParam(required = false) sort: String?,
        @RequestParam(required = false) keyword: String?,
    ): ApiResponse<ProfileDtos.PageResponse<ProfileDtos.PublicTutorialItem>> =
        ApiResponse.success(profileService.listPublicTutorials(userId, page, size, sort, keyword))

    @PostMapping("/{userId}/follow")
    fun followUser(@PathVariable userId: Long): ApiResponse<ProfileDtos.FollowStateResponse> =
        ApiResponse.success(profileService.followUser(userId))

    @DeleteMapping("/{userId}/follow")
    fun unfollowUser(@PathVariable userId: Long): ApiResponse<ProfileDtos.FollowStateResponse> =
        ApiResponse.success(profileService.unfollowUser(userId))
}

