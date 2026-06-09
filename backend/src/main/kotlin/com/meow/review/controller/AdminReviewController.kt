package com.meow.review.controller

import com.meow.common.api.ApiResponse
import com.meow.review.dto.AdminReviewDetailDTO
import com.meow.review.dto.AdminReviewListItemDTO
import com.meow.review.dto.AdminReviewOverviewDTO
import com.meow.review.dto.AdminReviewRecordDTO
import com.meow.review.dto.AdminStructureCheckDTO
import com.meow.review.service.AdminReviewService
import com.meow.tutorial.dto.PageResponse
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/admin/reviews")
@PreAuthorize("hasRole('ADMIN')")
class AdminReviewController(
    private val service: AdminReviewService,
) {
    @GetMapping("/overview")
    fun overview(): ApiResponse<AdminReviewOverviewDTO> =
        ApiResponse.success(service.overview())

    @GetMapping
    fun list(
        @RequestParam(required = false) view: String?,
        @RequestParam(defaultValue = "ALL") reviewStatus: String?,
        @RequestParam(required = false) keyword: String?,
        @RequestParam(defaultValue = "1") page: Int,
        @RequestParam(defaultValue = "20") size: Int,
        @RequestParam(defaultValue = "SUBMITTED_DESC") sort: String,
    ): ApiResponse<PageResponse<AdminReviewListItemDTO>> =
        ApiResponse.success(service.list(view, reviewStatus, keyword, page, size, sort))

    @GetMapping("/{tutorialId}")
    fun detail(@PathVariable tutorialId: Long): ApiResponse<AdminReviewDetailDTO> =
        ApiResponse.success(service.detail(tutorialId))

    @GetMapping("/{tutorialId}/structure-check")
    fun structureCheck(@PathVariable tutorialId: Long): ApiResponse<AdminStructureCheckDTO> =
        ApiResponse.success(service.structureCheck(tutorialId))

    @GetMapping("/{tutorialId}/records")
    fun records(@PathVariable tutorialId: Long): ApiResponse<List<AdminReviewRecordDTO>> =
        ApiResponse.success(service.records(tutorialId))
}
