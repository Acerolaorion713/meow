package com.meow.oss.dto.response

data class MultipartUploadPartsResponse(
    val uploadId: String,
    val bucket: String,
    val key: String,
    val totalParts: Int,
    val totalSize: Long,
    val uploadedParts: Int,
    val uploadedSize: Long,
    val parts: List<MultipartUploadPartItem>,
)

data class MultipartUploadPartItem(
    val partNumber: Int,
    val size: Long,
    val partHash: String? = null,
)
