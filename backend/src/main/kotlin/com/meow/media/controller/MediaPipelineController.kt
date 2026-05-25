package com.meow.media.controller

import com.meow.common.api.ApiResponse
import com.meow.common.exception.ApiErrorCodes
import com.meow.common.exception.BusinessException
import com.meow.common.util.SecurityUtil
import com.meow.gateway.DataGateway
import com.meow.gateway.query.FindMediaPipelineQuery
import com.meow.gateway.query.MediaPipelineSnapshot
import com.meow.gateway.query.findMediaPipeline
import com.meow.media.client.dto.CancelMediaPipelineResult
import com.meow.media.orchestration.MediaOrchestrationService
import com.meow.media.orchestration.dto.MediaPipelineSyncResult
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/media/pipelines")
class MediaPipelineController(
    private val dataGateway: DataGateway,
    private val mediaOrchestrationService: MediaOrchestrationService,
) {
    @GetMapping("/{pipelineId}")
    fun get(@PathVariable pipelineId: String): ApiResponse<MediaPipelineSnapshot> {
        requireAdmin()
        return ApiResponse.success(
            dataGateway.query.findMediaPipeline(FindMediaPipelineQuery(pipelineId))
                ?: throw BusinessException(ApiErrorCodes.NOT_FOUND, "media pipeline not found")
        )
    }

    @PostMapping("/{pipelineId}/sync")
    fun sync(@PathVariable pipelineId: String): ApiResponse<MediaPipelineSyncResult> {
        requireAdmin()
        return ApiResponse.success(mediaOrchestrationService.syncPipeline(pipelineId))
    }

    @PostMapping("/{pipelineId}/cancel")
    fun cancel(@PathVariable pipelineId: String): ApiResponse<CancelMediaPipelineResult> {
        requireAdmin()
        return ApiResponse.success(mediaOrchestrationService.cancelPipeline(pipelineId))
    }

    private fun requireAdmin() {
        val loginUser = SecurityUtil.getCurrentLoginUser()
        if (loginUser.authorities.none { it.authority == "ROLE_ADMIN" }) {
            throw BusinessException(ApiErrorCodes.FORBIDDEN, "admin role is required")
        }
    }
}
