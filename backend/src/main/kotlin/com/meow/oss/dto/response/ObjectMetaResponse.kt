package com.meow.oss.dto.response

import java.time.LocalDateTime

data class ObjectMetaResponse(
    val key: String,
    val size: Long,
    val mimeType: String?,
    val fileHash: String,
    val createdAt: LocalDateTime,
    val url: String,
)
