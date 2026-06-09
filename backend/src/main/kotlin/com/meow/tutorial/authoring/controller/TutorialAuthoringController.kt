package com.meow.tutorial.authoring.controller

import com.meow.common.api.ApiResponse
import com.meow.tutorial.authoring.dto.AuthoringTutorialDetailResponse
import com.meow.tutorial.authoring.dto.AuthoringTutorialListResponse
import com.meow.tutorial.authoring.dto.CreateTutorialDraftRequest
import com.meow.tutorial.authoring.dto.RejectTutorialReviewRequest
import com.meow.tutorial.authoring.dto.SourceResponse
import com.meow.tutorial.authoring.dto.SourceUpsertRequest
import com.meow.tutorial.authoring.dto.SourceValidateRequest
import com.meow.tutorial.authoring.dto.SourceValidationResultDTO
import com.meow.tutorial.authoring.dto.SubmitReviewResponse
import com.meow.tutorial.authoring.dto.TranscodeStatusDTO
import com.meow.tutorial.authoring.dto.UpdateTutorialDraftRequest
import com.meow.tutorial.authoring.service.TutorialAuthoringService
import com.meow.tutorial.dto.TutorialWorkspaceResponse
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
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

    @GetMapping("/me/tutorials/{tutorialId}/source")
    fun getSource(@PathVariable tutorialId: Long): ApiResponse<SourceResponse> =
        ApiResponse.success(service.getSource(tutorialId))

    @PutMapping("/me/tutorials/{tutorialId}/source")
    fun putSource(
        @PathVariable tutorialId: Long,
        @RequestBody request: SourceUpsertRequest,
    ): ApiResponse<SourceResponse> =
        ApiResponse.success(service.putSource(tutorialId, request.content))

    @PostMapping("/me/tutorials/{tutorialId}/source/validate")
    fun validateSource(
        @PathVariable tutorialId: Long,
        @RequestBody(required = false) request: SourceValidateRequest?,
    ): ApiResponse<SourceValidationResultDTO> =
        ApiResponse.success(service.validateSource(tutorialId, request?.content))

    @PostMapping("/me/tutorials/{tutorialId}/videos/{videoId}/transcode")
    fun transcode(
        @PathVariable tutorialId: Long,
        @PathVariable videoId: Long,
    ): ApiResponse<TranscodeStatusDTO> =
        ApiResponse.success(service.transcode(tutorialId, videoId))

    @GetMapping("/me/tutorials/{tutorialId}/videos/{videoId}/transcode-status")
    fun transcodeStatus(
        @PathVariable tutorialId: Long,
        @PathVariable videoId: Long,
    ): ApiResponse<TranscodeStatusDTO> =
        ApiResponse.success(service.transcodeStatus(tutorialId, videoId))

    @PostMapping("/me/tutorials/{tutorialId}/videos/{videoId}/retry-transcode")
    fun retryTranscode(
        @PathVariable tutorialId: Long,
        @PathVariable videoId: Long,
    ): ApiResponse<TranscodeStatusDTO> =
        ApiResponse.success(service.retryTranscode(tutorialId, videoId))

    @GetMapping("/me/tutorials/{tutorialId}/preview-workspace")
    fun previewWorkspace(@PathVariable tutorialId: Long): ApiResponse<TutorialWorkspaceResponse> =
        ApiResponse.success(service.previewWorkspace(tutorialId))

    @PostMapping("/tutorials/{tutorialId}/submit-review")
    fun submitReview(@PathVariable tutorialId: Long): ApiResponse<SubmitReviewResponse> =
        ApiResponse.success(service.submitReview(tutorialId))

    @PostMapping("/tutorials/{tutorialId}/withdraw-review")
    fun withdrawReview(@PathVariable tutorialId: Long): ApiResponse<SubmitReviewResponse> =
        ApiResponse.success(service.withdrawReview(tutorialId))

    @PostMapping("/me/tutorials/{tutorialId}/withdraw-to-draft")
    fun withdrawToDraft(@PathVariable tutorialId: Long): ApiResponse<SubmitReviewResponse> =
        ApiResponse.success(service.withdrawToDraft(tutorialId))

    @PostMapping("/me/tutorials/{tutorialId}/delist")
    fun delistAlias(@PathVariable tutorialId: Long): ApiResponse<SubmitReviewResponse> =
        ApiResponse.success(service.withdrawToDraft(tutorialId))

    @PostMapping("/tutorials/{tutorialId}/review/reject")
    fun rejectReview(
        @PathVariable tutorialId: Long,
        @RequestBody request: RejectTutorialReviewRequest,
    ): ApiResponse<SubmitReviewResponse> =
        ApiResponse.success(service.rejectReview(tutorialId, request))

    @DeleteMapping("/tutorials/{tutorialId}")
    fun deleteDraft(@PathVariable tutorialId: Long): ApiResponse<Void> {
        service.deleteDraft(tutorialId)
        return ApiResponse(0, "success", null)
    }
}
