package com.meow.resource.dto

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Positive
import jakarta.validation.constraints.PositiveOrZero
import jakarta.validation.constraints.Size
import java.time.OffsetDateTime

data class CreateUploadSessionRequest(
    @field:NotBlank
    val resourceType: String,
    @field:NotBlank
    val ownerType: String,
    @field:Positive
    val ownerId: Long,
    @field:NotBlank
    val purpose: String,
    @field:NotBlank
    @field:Size(max = 255)
    val fileName: String,
    @field:Size(max = 255)
    val contentType: String? = null,
    @field:PositiveOrZero
    val sizeBytes: Long? = null,
    @field:Pattern(regexp = "^[A-Fa-f0-9]{64}$")
    val sha256: String? = null,
    val metadata: Map<String, String>? = null,
)

data class UploadSessionResponse(
    val uploadSessionId: String,
    val resourceId: Long?,
    val resourceType: String,
    val ownerType: String,
    val ownerId: Long,
    val purpose: String,
    val url: String,
    val uploadUrl: String = url,
    val writeToken: String? = null,
    val fileName: String? = null,
    val contentType: String? = null,
    val sizeBytes: Long? = null,
    val sha256: String? = null,
    val status: String,
    val writeTokenExpiresAt: OffsetDateTime? = null,
    val expiresAt: OffsetDateTime,
    val completedAt: OffsetDateTime? = null,
    val canceledAt: OffsetDateTime? = null,
)

data class CompleteUploadSessionRequest(
    @field:PositiveOrZero
    val sizeBytes: Long? = null,
    @field:Pattern(regexp = "^[A-Fa-f0-9]{64}$")
    val sha256: String? = null,
)

data class ResourceMetadataResponse(
    val id: Long,
    val url: String,
    val resourceType: String,
    val ownerType: String,
    val ownerId: Long,
    val status: String,
    val contentType: String?,
    val sizeBytes: Long?,
    val sha256: String?,
    val createdAt: String?,
    val updatedAt: String?,
)

data class ResourceAccessUrlResponse(
    val resourceId: Long,
    val url: String,
    val expiresAt: String?,
)

data class StorageObjectHead(
    val sizeBytes: Long,
    val sha256: String?,
    val contentType: String?,
)
