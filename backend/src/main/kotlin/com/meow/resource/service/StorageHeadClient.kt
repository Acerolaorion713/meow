package com.meow.resource.service

import com.meow.common.exception.BusinessException
import com.meow.common.exception.ApiErrorCodes
import com.meow.common.exception.ErrorCode
import com.meow.oss.service.StorageService
import com.meow.resource.dto.StorageObjectHead
import org.springframework.stereotype.Component

interface StorageHeadClient {
    fun head(url: String): StorageObjectHead?
}

@Component
class OssObjectHeadClient(
    private val storageService: StorageService,
) : StorageHeadClient {
    override fun head(url: String): StorageObjectHead? {
        val (bucket, key) = parseFileUrl(url) ?: return null
        return try {
            val meta = storageService.getObjectMeta(bucket, key)
            StorageObjectHead(
                sizeBytes = meta.size,
                sha256 = meta.fileHash.takeIf { it.isNotBlank() },
                contentType = meta.mimeType,
            )
        } catch (ex: BusinessException) {
            if (ex.code == ApiErrorCodes.NOT_FOUND || ex.code == ErrorCode.STORAGE_OBJECT_NOT_FOUND.code) null else throw ex
        }
    }

    private fun parseFileUrl(url: String): Pair<String, String>? {
        val prefix = "/file/"
        if (!url.startsWith(prefix)) return null
        val rest = url.removePrefix(prefix)
        val bucket = rest.substringBefore('/', missingDelimiterValue = "")
        val key = rest.substringAfter('/', missingDelimiterValue = "")
        return if (bucket.isBlank() || key.isBlank()) null else bucket to key
    }
}
