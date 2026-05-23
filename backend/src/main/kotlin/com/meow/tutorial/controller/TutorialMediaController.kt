package com.meow.tutorial.controller

import com.meow.common.api.ApiResponse
import com.meow.tutorial.dto.ReviewApproveResponse
import com.meow.tutorial.dto.TutorialWorkspaceResponse
import com.meow.tutorial.service.TutorialMediaService
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/tutorials")
class TutorialMediaController(
    private val service: TutorialMediaService,
) {
    @PostMapping("/{tutorialId}/review/approve")
    fun approve(@PathVariable tutorialId: Long): ApiResponse<ReviewApproveResponse> =
        ApiResponse.success(service.approveReview(tutorialId))

    @GetMapping("/{tutorialId}/workspace")
    fun workspace(@PathVariable tutorialId: Long): ApiResponse<TutorialWorkspaceResponse> =
        ApiResponse.success(service.getWorkspace(tutorialId))
}
