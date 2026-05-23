package com.meow.resource.dto

import java.time.OffsetDateTime

data class CreateUploadSessionRequest(
    val resourceType: String,
    val ownerType: String,
    val ownerId: Long,
    val purpose: String,
    val fileName: String,
    val contentType: String? = null,
    val sizeBytes: Long? = null,
    val sha256: String? = null,
    val metadata: Map<String, String> = emptyMap(),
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

data class StorageObjectHead(
    val sizeBytes: Long,
    val sha256: String?,
    val contentType: String?,
)
