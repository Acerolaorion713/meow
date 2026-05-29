package com.meow.oss.security

import com.fasterxml.jackson.databind.ObjectMapper
import com.meow.common.exception.ApiErrorCodes
import com.meow.common.exception.BusinessException
import com.meow.oss.config.StorageAuthProperties
import java.math.BigInteger
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.interfaces.RSAPublicKey
import java.security.spec.RSAPublicKeySpec
import java.time.Instant
import java.util.Base64
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import org.springframework.core.io.DefaultResourceLoader
import org.springframework.core.io.Resource
import org.springframework.stereotype.Component

@Component
class JwksKeyProvider(
    private val authProperties: StorageAuthProperties,
    private val objectMapper: ObjectMapper,
) {
    private val resourceLoader = DefaultResourceLoader()
    private val lock = ReentrantLock()

    @Volatile
    private var cached: CachedJwks? = null

    fun getKey(kid: String?, forceRefresh: Boolean = false): RSAPublicKey {
        val current = cached
        if (forceRefresh || current == null || current.isExpired()) {
            refresh(force = forceRefresh)
        }
        val keys = cached?.keys.orEmpty()
        if (keys.isEmpty()) {
            throw BusinessException(ApiErrorCodes.ACCESS_TOKEN_INVALID, "JWKS 公钥集为空")
        }
        if (kid.isNullOrBlank()) {
            if (keys.size == 1) {
                return keys.values.first()
            }
            throw BusinessException(ApiErrorCodes.ACCESS_TOKEN_INVALID, "JWT 缺少 kid")
        }
        return keys[kid] ?: throw BusinessException(ApiErrorCodes.ACCESS_TOKEN_INVALID, "kid=$kid 的公钥不存在")
    }

    private fun refresh(force: Boolean = false) {
        lock.withLock {
            val current = cached
            if (!force && current != null && !current.isExpired()) {
                return
            }
            cached = CachedJwks(loadJwks(), Instant.now(), authProperties.jwksCacheSeconds.coerceIn(MIN_JWKS_CACHE_SECONDS, MAX_JWKS_CACHE_SECONDS))
        }
    }

    private fun loadJwks(): Map<String, RSAPublicKey> {
        val jwksJson = loadJwksJson()
        val root = objectMapper.readTree(jwksJson)
        val keysNode = root.path("keys")
        if (!keysNode.isArray) {
            throw BusinessException(ApiErrorCodes.ACCESS_TOKEN_INVALID, "JWKS 格式非法")
        }
        val keyFactory = KeyFactory.getInstance("RSA")
        val result = LinkedHashMap<String, RSAPublicKey>()

        keysNode.forEach { node ->
            val kty = node.path("kty").asText()
            if (kty != "RSA") {
                return@forEach
            }
            val n = node.path("n").asText()
            val e = node.path("e").asText()
            val kid = node.path("kid").asText()
            if (n.isBlank() || e.isBlank() || kid.isBlank()) {
                return@forEach
            }
            val modulus = BigInteger(1, Base64.getUrlDecoder().decode(n))
            val exponent = BigInteger(1, Base64.getUrlDecoder().decode(e))
            val keySpec = RSAPublicKeySpec(modulus, exponent)
            val publicKey = keyFactory.generatePublic(keySpec) as RSAPublicKey
            result[kid] = publicKey
        }
        if (result.isEmpty()) {
            throw BusinessException(ApiErrorCodes.ACCESS_TOKEN_INVALID, "JWKS 未包含 RSA 公钥")
        }
        return result
    }

    private fun loadJwksJson(): String {
        val url = authProperties.jwksUrl.trim()
        if (url.isBlank()) {
            throw BusinessException(ApiErrorCodes.ACCESS_TOKEN_INVALID, "JWKS URL 未配置")
        }
        val resource = resolveResource(url)
        return if (resource != null && resource.exists()) {
            resource.inputStream.use { it.readBytes().toString(StandardCharsets.UTF_8) }
        } else {
            val connection = java.net.URI.create(url).toURL().openConnection()
            connection.connectTimeout = authProperties.jwksConnectTimeoutMillis
            connection.readTimeout = authProperties.jwksReadTimeoutMillis
            connection.getInputStream().use { it.readBytes().toString(StandardCharsets.UTF_8) }
        }
    }

    private fun resolveResource(value: String): Resource? {
        if (value.startsWith("classpath:") || value.startsWith("file:")) {
            return resourceLoader.getResource(value)
        }
        val pathResource = resourceLoader.getResource("file:$value")
        return if (pathResource.exists()) pathResource else null
    }

    private data class CachedJwks(
        val keys: Map<String, RSAPublicKey>,
        val loadedAt: Instant,
        val ttlSeconds: Long,
    ) {
        fun isExpired(): Boolean = Instant.now().isAfter(loadedAt.plusSeconds(ttlSeconds))
    }

    private companion object {
        private const val MIN_JWKS_CACHE_SECONDS = 5L
        private const val MAX_JWKS_CACHE_SECONDS = 86400L
    }
}
