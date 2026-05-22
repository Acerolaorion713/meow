package com.meow.content.entity

import java.time.OffsetDateTime

data class Resources(
    var id: Long? = null,
    var url: String = "",
    var resourceType: String = "IMAGE",
    var ownerType: String = "TUTORIAL",
    var ownerId: Long = 0,
    var fileName: String? = null,
    var contentType: String? = null,
    var sizeBytes: Long? = null,
    var sha256: String? = null,
    var visibility: String = "PRIVATE",
    var status: String = "CREATED",
    var createdBy: Long = 0,
    var createdAt: OffsetDateTime? = null,
    var updatedAt: OffsetDateTime? = null,
    var deletedAt: OffsetDateTime? = null,
)
