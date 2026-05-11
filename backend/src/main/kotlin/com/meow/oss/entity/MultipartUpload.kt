package com.meow.oss.entity

import java.time.LocalDateTime

data class MultipartUpload(
    var id: Long? = null,
    var uploadId: String = "",
    var bucketName: String = "",
    var objectKey: String = "",
    var contentType: String? = null,
    var fileHash: String? = null,
    var totalSize: Long = 0,
    var totalParts: Int = 0,
    var uploadedParts: Int = 0,
    var createdAt: LocalDateTime = LocalDateTime.now(),
    var expiresAt: LocalDateTime = LocalDateTime.now().plusHours(24),
)
