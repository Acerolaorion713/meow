package com.meow.oss.entity

import java.time.LocalDateTime

data class MultipartUpload(
    var id: Long? = null,
    var originalFilename: String = "",
    var contentType: String? = null,
    var status: String = "INITIATED",
    var createdAt: LocalDateTime = LocalDateTime.now(),
    var completedAt: LocalDateTime? = null,
)
