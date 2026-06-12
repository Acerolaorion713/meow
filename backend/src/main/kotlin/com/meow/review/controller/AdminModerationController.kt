package com.meow.review.controller

import com.meow.common.api.ApiResponse
import com.meow.review.dto.AdminUserStatusResponse
import com.meow.review.dto.ModerationReasonRequest
import com.meow.review.dto.TutorialModerationStateResponse
import com.meow.review.service.AdminModerationService
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
class AdminModerationController(
    private val service: AdminModerationService,
) {
    @PostMapping("/tutorials/{tutorialId}/delist")
    fun delistTutorial(
        @PathVariable tutorialId: Long,
        @RequestBody(required = false) request: ModerationReasonRequest?,
    ): ApiResponse<TutorialModerationStateResponse> =
        ApiResponse.success(service.delistTutorial(tutorialId, request?.reason))

    @PostMapping("/tutorials/{tutorialId}/restore")
    fun restoreTutorial(@PathVariable tutorialId: Long): ApiResponse<TutorialModerationStateResponse> =
        ApiResponse.success(service.restoreTutorial(tutorialId))

    @PostMapping("/users/{userId}/ban")
    fun banUser(
        @PathVariable userId: Long,
        @RequestBody(required = false) request: ModerationReasonRequest?,
    ): ApiResponse<AdminUserStatusResponse> =
        ApiResponse.success(service.banUser(userId, request?.reason))

    @PostMapping("/users/{userId}/unban")
    fun unbanUser(@PathVariable userId: Long): ApiResponse<AdminUserStatusResponse> =
        ApiResponse.success(service.unbanUser(userId))
}
