package com.meow.tutorial.controller

import com.meow.common.api.ApiResponse
import com.meow.tutorial.dto.ReviewApproveResponse
import com.meow.tutorial.dto.ContinueLearningDto
import com.meow.tutorial.dto.CanvasCommentDto
import com.meow.tutorial.dto.CreateCommentRequest
import com.meow.tutorial.dto.HomeTutorialDto
import com.meow.tutorial.dto.PageResponse
import com.meow.tutorial.dto.ProgressPatchRequest
import com.meow.tutorial.dto.ProgressResponse
import com.meow.tutorial.dto.TutorialNoteRequest
import com.meow.tutorial.dto.TutorialNoteResponse
import com.meow.tutorial.dto.TutorialLikeResponse
import com.meow.tutorial.dto.TutorialSaveResponse
import com.meow.tutorial.dto.TutorialWorkspaceResponse
import com.meow.tutorial.dto.UserFollowResponse
import com.meow.tutorial.service.TutorialMediaService
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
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

    @PatchMapping("/{tutorialId}/progress")
    fun updateProgress(
        @PathVariable tutorialId: Long,
        @RequestBody request: ProgressPatchRequest,
    ): ApiResponse<ProgressResponse> =
        ApiResponse.success(service.updateProgress(tutorialId, request))

    @GetMapping("/{tutorialId}/note")
    fun getTutorialNote(@PathVariable tutorialId: Long): ApiResponse<TutorialNoteResponse?> =
        ApiResponse.success(service.getTutorialNote(tutorialId))

    @PutMapping("/{tutorialId}/note")
    fun saveTutorialNote(
        @PathVariable tutorialId: Long,
        @RequestBody request: TutorialNoteRequest,
    ): ApiResponse<TutorialNoteResponse?> =
        ApiResponse.success(service.saveTutorialNote(tutorialId, request))

    @PostMapping("/{tutorialId}/like")
    fun likeTutorial(@PathVariable tutorialId: Long): ApiResponse<TutorialLikeResponse> =
        ApiResponse.success(service.likeTutorial(tutorialId))

    @DeleteMapping("/{tutorialId}/like")
    fun unlikeTutorial(@PathVariable tutorialId: Long): ApiResponse<TutorialLikeResponse> =
        ApiResponse.success(service.unlikeTutorial(tutorialId))

    @PostMapping("/{tutorialId}/save")
    fun saveTutorial(@PathVariable tutorialId: Long): ApiResponse<TutorialSaveResponse> =
        ApiResponse.success(service.saveTutorial(tutorialId))

    @DeleteMapping("/{tutorialId}/save")
    fun unsaveTutorial(@PathVariable tutorialId: Long): ApiResponse<TutorialSaveResponse> =
        ApiResponse.success(service.unsaveTutorial(tutorialId))

    @GetMapping("/{tutorialId}/comments")
    fun listComments(
        @PathVariable tutorialId: Long,
        @RequestParam(required = false, defaultValue = "1") page: Int,
        @RequestParam(required = false, defaultValue = "20") size: Int,
    ): ApiResponse<PageResponse<CanvasCommentDto>> =
        ApiResponse.success(service.listComments(tutorialId, page, size))

    @PostMapping("/{tutorialId}/comments")
    fun createComment(
        @PathVariable tutorialId: Long,
        @RequestBody request: CreateCommentRequest,
    ): ApiResponse<CanvasCommentDto> =
        ApiResponse.success(service.createComment(tutorialId, request))

    @DeleteMapping("/{tutorialId}/comments/{commentId}")
    fun deleteComment(
        @PathVariable tutorialId: Long,
        @PathVariable commentId: Long,
    ): ApiResponse<Void> {
        service.deleteComment(tutorialId, commentId)
        return ApiResponse.success("success")
    }

    @GetMapping
    fun listTutorials(
        @RequestParam(required = false) keyword: String?,
        @RequestParam(required = false, defaultValue = "RECOMMENDED") sort: String?,
        @RequestParam(required = false, defaultValue = "1") page: Int,
        @RequestParam(required = false, defaultValue = "20") size: Int,
    ): ApiResponse<PageResponse<HomeTutorialDto>> =
        ApiResponse.success(service.listHomeTutorials(keyword, sort, page, size))
}

@RestController
@RequestMapping("/api/me")
class MeTutorialController(
    private val service: TutorialMediaService,
) {
    @GetMapping("/continue-learning")
    fun continueLearning(): ApiResponse<ContinueLearningDto?> =
        ApiResponse.success(service.continueLearning())
}
