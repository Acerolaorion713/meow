package com.meow.tutorial.authoring.controller

import com.meow.common.api.ApiResponse
import com.meow.tutorial.authoring.dto.AuthoringTutorialDetailResponse
import com.meow.tutorial.authoring.dto.AuthoringTutorialListResponse
import com.meow.tutorial.authoring.dto.CreateTutorialDraftRequest
import com.meow.tutorial.authoring.dto.RejectTutorialReviewRequest
import com.meow.tutorial.authoring.dto.SubmitReviewResponse
import com.meow.tutorial.authoring.dto.UpdateTutorialDraftRequest
import com.meow.tutorial.authoring.service.TutorialAuthoringService
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api")
class TutorialAuthoringController(
    private val service: TutorialAuthoringService,
) {
    @PostMapping("/tutorials")
    fun createDraft(@RequestBody request: CreateTutorialDraftRequest): ApiResponse<AuthoringTutorialDetailResponse> =
        ApiResponse.success(service.createDraft(request))

    @PatchMapping("/tutorials/{tutorialId}")
    fun updateDraft(
        @PathVariable tutorialId: Long,
        @RequestBody request: UpdateTutorialDraftRequest,
    ): ApiResponse<AuthoringTutorialDetailResponse> =
        ApiResponse.success(service.updateDraft(tutorialId, request))

    @GetMapping("/me/tutorials")
    fun listMine(
        @RequestParam(required = false) status: String?,
        @RequestParam(required = false) reviewStatus: String?,
        @RequestParam(required = false) keyword: String?,
        @RequestParam(required = false, defaultValue = "1") page: Int,
        @RequestParam(required = false, defaultValue = "20") size: Int,
        @RequestParam(required = false, defaultValue = "UPDATED_DESC") sort: String,
    ): ApiResponse<AuthoringTutorialListResponse> =
        ApiResponse.success(service.listMine(status, reviewStatus, keyword, page, size, sort))

    @GetMapping("/me/tutorials/{tutorialId}")
    fun detail(@PathVariable tutorialId: Long): ApiResponse<AuthoringTutorialDetailResponse> =
        ApiResponse.success(service.detail(tutorialId))

    @PostMapping("/tutorials/{tutorialId}/submit-review")
    fun submitReview(@PathVariable tutorialId: Long): ApiResponse<SubmitReviewResponse> =
        ApiResponse.success(service.submitReview(tutorialId))

    @PostMapping("/tutorials/{tutorialId}/withdraw-review")
    fun withdrawReview(@PathVariable tutorialId: Long): ApiResponse<SubmitReviewResponse> =
        ApiResponse.success(service.withdrawReview(tutorialId))

    @PostMapping("/tutorials/{tutorialId}/review/reject")
    fun rejectReview(
        @PathVariable tutorialId: Long,
        @RequestBody request: RejectTutorialReviewRequest,
    ): ApiResponse<SubmitReviewResponse> =
        ApiResponse.success(service.rejectReview(tutorialId, request))

    @DeleteMapping("/tutorials/{tutorialId}")
    fun deleteDraft(@PathVariable tutorialId: Long): ApiResponse<SubmitReviewResponse> =
        ApiResponse.success(service.deleteDraft(tutorialId))
}
