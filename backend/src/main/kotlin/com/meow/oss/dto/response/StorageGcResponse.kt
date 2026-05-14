package com.meow.oss.dto.response

data class StorageGcResponse(
    val expiredUploads: Int,
    val deletedPartFiles: Int,
    val deletedManifestFiles: Int,
    val deletedObjectPartRows: Int,
)
