package com.meow.oss.security

import com.meow.common.exception.BusinessException
import com.meow.common.exception.ApiErrorCodes
import com.meow.oss.config.StorageProperties
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.Instant
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import org.springframework.stereotype.Component

@Component
class PrivateReadUrlSigner(
    private val storageProperties: StorageProperties,
) {
    fun createSignature(bucket: String, key: String, expireSeconds: Long?): Pair<String, Long> {
        val ttl = (expireSeconds ?: storageProperties.readSignExpireSeconds)
            .coerceAtLeast(30)
            .coerceAtMost(7 * 24 * 3600)
        val expires = nowEpochSecond() + ttl
        return signPayload("r:$bucket:$key:$expires") to expires
    }

    fun verifySignature(bucket: String, key: String, expires: Long, sign: String) {
        if (expires < nowEpochSecond()) {
            throw BusinessException(ApiErrorCodes.ACCESS_TOKEN_EXPIRED, "private read signature expired")
        }
        val expected = signPayload("r:$bucket:$key:$expires")
        if (!constantTimeEquals(expected, sign)) {
            throw BusinessException(ApiErrorCodes.ACCESS_TOKEN_INVALID, "private read signature invalid")
        }
    }

    private fun signPayload(payload: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(storageProperties.tokenSecret.toByteArray(StandardCharsets.UTF_8), "HmacSHA256"))
        return Base64.getUrlEncoder().withoutPadding().encodeToString(mac.doFinal(payload.toByteArray(StandardCharsets.UTF_8)))
    }

    private fun constantTimeEquals(left: String, right: String): Boolean {
        val leftBytes = left.toByteArray(StandardCharsets.UTF_8)
        val rightBytes = right.toByteArray(StandardCharsets.UTF_8)
        return MessageDigest.isEqual(leftBytes, rightBytes)
    }

    private fun nowEpochSecond(): Long = Instant.now().epochSecond
}
