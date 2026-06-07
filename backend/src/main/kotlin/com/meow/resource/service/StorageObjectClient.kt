package com.meow.resource.service

import com.meow.common.exception.ApiErrorCodes
import com.meow.common.exception.BusinessException
import com.meow.oss.service.StorageService
import com.meow.resource.dto.StorageObjectHead
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.nio.charset.StandardCharsets
import org.springframework.stereotype.Component

interface StorageObjectClient {
    fun readText(url: String, maxBytes: Long = 1024 * 1024): String
    fun putText(url: String, contentType: String, content: String): StorageObjectHead
}

@Component
class OssStorageObjectClient(
    private val storageService: StorageService,
) : StorageObjectClient {
    override fun readText(url: String, maxBytes: Long): String {
        val (bucket, key) = parseFileUrl(url)
        val meta = storageService.getObjectMeta(bucket, key)
        if (meta.size > maxBytes) {
            throw BusinessException(ApiErrorCodes.PARAM_INVALID, "source content is too large")
        }
        val output = ByteArrayOutputStream(meta.size.toInt().coerceAtLeast(0))
        storageService.writeObjectRange(bucket, key, 0, (meta.size - 1).coerceAtLeast(0), output)
        return output.toString(StandardCharsets.UTF_8)
    }

    override fun putText(url: String, contentType: String, content: String): StorageObjectHead {
        val (bucket, key) = parseFileUrl(url)
        val bytes = content.toByteArray(StandardCharsets.UTF_8)
        storageService.putObject(bucket, key, ByteArrayInputStream(bytes), contentType, bytes.size.toLong())
        return StorageObjectHead(bytes.size.toLong(), sha256Hex(bytes), contentType)
    }

    private fun parseFileUrl(url: String): Pair<String, String> {
        if (!url.startsWith("/file/") || ".." in url) {
            throw BusinessException(ApiErrorCodes.PARAM_INVALID, "invalid storage url")
        }
        val rest = url.removePrefix("/file/")
        val bucket = rest.substringBefore('/', "")
        val key = rest.substringAfter('/', "")
        if (bucket.isBlank() || key.isBlank() || key.startsWith('/')) {
            throw BusinessException(ApiErrorCodes.PARAM_INVALID, "invalid storage url")
        }
        return bucket to key
    }

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { "%02x".format(it) }
}
