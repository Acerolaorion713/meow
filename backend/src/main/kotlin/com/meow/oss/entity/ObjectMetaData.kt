package com.meow.oss.entity

import java.time.LocalDateTime

data class ObjectMetaData(
    var id: Long? = null,
    var bucketName: String = "",
    var objectKey: String = "",
    var physicalPath: String = "",
    var fileHash: String = "",
    var storageType: String = "file",
    var mimeType: String? = null,
    var size: Long = 0,
    var createdAt: LocalDateTime = LocalDateTime.now(),
)
