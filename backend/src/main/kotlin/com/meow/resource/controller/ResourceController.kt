package com.meow.resource.controller

import com.meow.common.api.ApiResponse
import com.meow.resource.dto.CompleteUploadSessionRequest
import com.meow.resource.dto.CreateUploadSessionRequest
import com.meow.resource.dto.ResourceAccessUrlResponse
import com.meow.resource.dto.ResourceMetadataResponse
import com.meow.resource.dto.UploadSessionResponse
import com.meow.resource.service.ResourceService
import jakarta.validation.Valid
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/resources")
class ResourceController(
    private val resourceService: ResourceService,
) {
    @GetMapping("/{resourceId}")
    fun getResource(@PathVariable resourceId: Long): ApiResponse<ResourceMetadataResponse> =
        ApiResponse.success(resourceService.getResource(resourceId))

    @PostMapping("/{resourceId}/access-url")
    fun createAccessUrl(@PathVariable resourceId: Long): ApiResponse<ResourceAccessUrlResponse> =
        ApiResponse.success(resourceService.createAccessUrl(resourceId))

    @DeleteMapping("/{resourceId}")
    fun deleteResource(@PathVariable resourceId: Long): ApiResponse<Void> {
        resourceService.deleteResource(resourceId)
        return ApiResponse(0, "success", null)
    }

    @PostMapping("/upload-sessions")
    fun createUploadSession(@Valid @RequestBody request: CreateUploadSessionRequest): ApiResponse<UploadSessionResponse> =
        ApiResponse.success(resourceService.createUploadSession(request))

    @GetMapping("/upload-sessions/{uploadSessionId}")
    fun getUploadSession(@PathVariable uploadSessionId: String): ApiResponse<UploadSessionResponse> =
        ApiResponse.success(resourceService.getUploadSession(uploadSessionId))

    @PostMapping("/upload-sessions/{uploadSessionId}/complete")
    fun completeUploadSession(
        @PathVariable uploadSessionId: String,
        @Valid @RequestBody(required = false) request: CompleteUploadSessionRequest?,
    ): ApiResponse<UploadSessionResponse> =
        ApiResponse.success(resourceService.completeUploadSession(uploadSessionId, request))

    @PostMapping("/upload-sessions/{uploadSessionId}/cancel")
    fun cancelUploadSession(@PathVariable uploadSessionId: String): ApiResponse<UploadSessionResponse> =
        ApiResponse.success(resourceService.cancelUploadSession(uploadSessionId))
}
