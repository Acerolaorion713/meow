package com.meow.oss.entity

import java.time.LocalDateTime

data class MultipartUploadPart(
    var id: Long? = null,
    var uploadId: String = "",
    var partNumber: Int = 0,
    var partHash: String = "",
    var size: Long = 0,
    var createdAt: LocalDateTime = LocalDateTime.now(),
)
