package com.meow.profile.controller

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.meow.common.api.ApiResponse
import com.meow.profile.dto.ProfileDtos
import com.meow.profile.service.ProfileService
import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@Validated
@RestController
@RequestMapping("/api/profile")
class ProfileController(
    private val profileService: ProfileService,
    private val objectMapper: ObjectMapper,
) {
    @GetMapping
    fun getProfile(): ApiResponse<ProfileDtos.ProfileOverviewResponse> =
        ApiResponse.success(profileService.getProfileOverview())

    @PatchMapping
    fun updateProfile(
        @RequestBody body: JsonNode,
        servletRequest: HttpServletRequest,
    ): ApiResponse<ProfileDtos.ProfileUserResponse> {
        val avatarUrlPresent = body.has("avatarUrl")
        val profileBackgroundUrlPresent = body.has("profileBackgroundUrl")
        val request = objectMapper.treeToValue(body, ProfileDtos.UpdateProfileRequest::class.java)
        val effectiveRequest = request.copy(
            clearAvatar = avatarUrlPresent && request.avatarUrl == null,
            clearProfileBackground = profileBackgroundUrlPresent && request.profileBackgroundUrl == null,
        )
        return ApiResponse.success(profileService.updateProfile(effectiveRequest))
    }

    @PatchMapping("/password")
    fun changePassword(@Valid @RequestBody request: ProfileDtos.ChangePasswordRequest): ApiResponse<Void> {
        profileService.changePassword(request)
        return ApiResponse.success("success")
    }

    @DeleteMapping("/account")
    fun disableAccount(@Valid @RequestBody request: ProfileDtos.DisableAccountRequest): ApiResponse<Void> {
        profileService.disableAccount(request)
        return ApiResponse.success("success")
    }

    @GetMapping("/learning")
    fun listLearning(
        @RequestParam(defaultValue = "1") page: Int,
        @RequestParam(defaultValue = "20") size: Int,
        @RequestParam(required = false) status: String?,
        @RequestParam(required = false) sort: String?,
        @RequestParam(required = false) keyword: String?,
    ): ApiResponse<ProfileDtos.PageResponse<ProfileDtos.ProfileLearningItem>> =
        ApiResponse.success(profileService.listLearning(page, size, status, sort, keyword))

    @DeleteMapping("/learning/tutorials/{tutorialId}")
    fun deleteLearning(@PathVariable tutorialId: Long): ApiResponse<Void> {
        profileService.deleteLearning(tutorialId)
        return ApiResponse.success("success")
    }

    @PostMapping("/learning/batch-delete")
    fun batchDeleteLearning(@Valid @RequestBody request: ProfileDtos.BatchDeleteLearningRequest): ApiResponse<ProfileDtos.BatchDeleteResult> =
        ApiResponse.success(profileService.batchDeleteLearning(request))

    @DeleteMapping("/learning")
    fun clearLearning(): ApiResponse<ProfileDtos.BatchDeleteResult> =
        ApiResponse.success(profileService.clearLearning())

    @GetMapping("/notes")
    fun listNotes(
        @RequestParam(defaultValue = "1") page: Int,
        @RequestParam(defaultValue = "20") size: Int,
        @RequestParam(required = false) keyword: String?,
    ): ApiResponse<ProfileDtos.PageResponse<ProfileDtos.ProfileNoteItem>> =
        ApiResponse.success(profileService.listNotes(page, size, keyword))

    @DeleteMapping("/notes/tutorials/{tutorialId}")
    fun deleteNote(@PathVariable tutorialId: Long): ApiResponse<Void> {
        profileService.deleteNote(tutorialId)
        return ApiResponse.success("success")
    }

    @PostMapping("/notes/batch-delete")
    fun batchDeleteNotes(@Valid @RequestBody request: ProfileDtos.BatchDeleteNotesRequest): ApiResponse<ProfileDtos.BatchDeleteResult> =
        ApiResponse.success(profileService.batchDeleteNotes(request))

    @DeleteMapping("/notes")
    fun clearNotes(): ApiResponse<ProfileDtos.BatchDeleteResult> =
        ApiResponse.success(profileService.clearNotes())

    @GetMapping("/history")
    fun listHistory(
        @RequestParam(defaultValue = "1") page: Int,
        @RequestParam(defaultValue = "20") size: Int,
        @RequestParam(required = false) keyword: String?,
    ): ApiResponse<ProfileDtos.PageResponse<ProfileDtos.ProfileHistoryItem>> =
        ApiResponse.success(profileService.listHistory(page, size, keyword))

    @DeleteMapping("/history/tutorials/{tutorialId}")
    fun deleteHistory(@PathVariable tutorialId: Long): ApiResponse<Void> {
        profileService.deleteHistory(tutorialId)
        return ApiResponse.success("success")
    }

    @PostMapping("/history/batch-delete")
    fun batchDeleteHistory(@Valid @RequestBody request: ProfileDtos.BatchDeleteHistoryRequest): ApiResponse<ProfileDtos.BatchDeleteResult> =
        ApiResponse.success(profileService.batchDeleteHistory(request))

    @DeleteMapping("/history")
    fun clearHistory(): ApiResponse<ProfileDtos.BatchDeleteResult> =
        ApiResponse.success(profileService.clearHistory())

    @GetMapping("/saves")
    fun listSaves(
        @RequestParam(defaultValue = "1") page: Int,
        @RequestParam(defaultValue = "20") size: Int,
        @RequestParam(required = false) sort: String?,
        @RequestParam(required = false) keyword: String?,
    ): ApiResponse<ProfileDtos.PageResponse<ProfileDtos.ProfileSaveItem>> =
        ApiResponse.success(profileService.listSaves(page, size, sort, keyword))

    @GetMapping("/likes")
    fun listLikes(
        @RequestParam(defaultValue = "1") page: Int,
        @RequestParam(defaultValue = "5") size: Int,
        @RequestParam(required = false) keyword: String?,
    ): ApiResponse<ProfileDtos.PageResponse<ProfileDtos.ProfileLikeItem>> =
        ApiResponse.success(profileService.listLikes(page, size, keyword))

    @GetMapping("/following/users")
    fun listFollowingUsers(
        @RequestParam(defaultValue = "1") page: Int,
        @RequestParam(defaultValue = "5") size: Int,
    ): ApiResponse<ProfileDtos.PageResponse<ProfileDtos.ProfileFollowUserItem>> =
        ApiResponse.success(profileService.listFollowingUsers(page, size))

    @GetMapping("/following/communities")
    fun listFollowingCommunities(
        @RequestParam(defaultValue = "1") page: Int,
        @RequestParam(defaultValue = "5") size: Int,
    ): ApiResponse<ProfileDtos.PageResponse<ProfileDtos.ProfileFollowCommunityItem>> =
        ApiResponse.success(profileService.listFollowingCommunities(page, size))

    @GetMapping("/submissions")
    fun listSubmissions(
        @RequestParam(defaultValue = "1") page: Int,
        @RequestParam(defaultValue = "20") size: Int,
        @RequestParam(required = false) status: String?,
        @RequestParam(required = false) reviewStatus: String?,
        @RequestParam(required = false) sort: String?,
        @RequestParam(required = false) keyword: String?,
    ): ApiResponse<ProfileDtos.PageResponse<ProfileDtos.ProfileSubmissionItem>> =
        ApiResponse.success(profileService.listSubmissions(page, size, status, reviewStatus, sort, keyword))
}
