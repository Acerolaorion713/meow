package com.meow.content.entity

import java.time.OffsetDateTime

data class ResourceUploadSessions(
    var id: String = "",
    var resourceId: Long? = null,
    var userId: Long = 0,
    var resourceType: String = "IMAGE",
    var ownerType: String = "TUTORIAL",
    var ownerId: Long = 0,
    var purpose: String = "upload_cover",
    var url: String = "",
    var fileName: String? = null,
    var contentType: String? = null,
    var sizeBytes: Long? = null,
    var sha256: String? = null,
    var status: String = "CREATED",
    var writeTokenExpiresAt: OffsetDateTime? = null,
    var expiresAt: OffsetDateTime? = null,
    var completedAt: OffsetDateTime? = null,
    var canceledAt: OffsetDateTime? = null,
    var failedReason: String? = null,
    var createdAt: OffsetDateTime? = null,
    var updatedAt: OffsetDateTime? = null,
)
