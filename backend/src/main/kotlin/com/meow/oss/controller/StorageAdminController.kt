package com.meow.oss.controller

import com.meow.common.api.ApiResponse
import com.meow.oss.dto.response.StorageGcResponse
import com.meow.oss.service.StorageService
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/storage/admin")
class StorageAdminController(private val storageService: StorageService) {

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/gc")
    fun runGc(): ApiResponse<StorageGcResponse> {
        val result = storageService.runGarbageCollector()
        return ApiResponse.success(result)
    }
}
