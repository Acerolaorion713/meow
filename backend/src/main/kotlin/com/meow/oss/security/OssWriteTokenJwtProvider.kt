package com.meow.oss.security

import com.fasterxml.jackson.databind.ObjectMapper
import com.meow.common.exception.BusinessException
import com.meow.common.exception.ErrorCode
import com.meow.oss.config.StorageAuthProperties
import io.jsonwebtoken.Claims
import io.jsonwebtoken.ExpiredJwtException
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.MalformedJwtException
import io.jsonwebtoken.SignatureAlgorithm
import io.jsonwebtoken.UnsupportedJwtException
import io.jsonwebtoken.io.Decoders
import io.jsonwebtoken.security.SignatureException
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.PrivateKey
import java.security.spec.PKCS8EncodedKeySpec
import java.time.Instant
import java.util.Date
import org.springframework.core.io.DefaultResourceLoader
import org.springframework.core.io.Resource
import org.springframework.stereotype.Component

@Component
class OssWriteTokenJwtProvider(
    private val authProperties: StorageAuthProperties,
    private val jwksKeyProvider: JwksKeyProvider,
    private val objectMapper: ObjectMapper,
) {
    private val resourceLoader = DefaultResourceLoader()
    private val privateKey: PrivateKey by lazy {
        val pem = resolvePrivateKeyPem(authProperties.privateKeyPem)
        parsePrivateKey(pem)
    }

    fun createToken(bucket: String, key: String, expiresEpochSecond: Long): String {
        val now = Instant.now()
        return Jwts.builder()
            .setIssuer(authProperties.issuer)
            .setSubject("oss-write-token")
            .claim("action", "oss:PutObject")
            .claim("bucket", bucket)
            .claim("key", key)
            .setIssuedAt(Date.from(now))
            .setExpiration(Date.from(Instant.ofEpochSecond(expiresEpochSecond)))
            .setHeaderParam("kid", authProperties.keyId)
            .signWith(privateKey, SignatureAlgorithm.RS256)
            .compact()
    }

    fun verifyToken(bucket: String, key: String, token: String) {
        val kid = extractKid(token)
        val claims = parseClaims(token, kid)

        val action = claims["action", String::class.java]
        val tokenBucket = claims["bucket", String::class.java]
        val tokenKey = claims["key", String::class.java]
        if (action != "oss:PutObject" || tokenBucket != bucket || tokenKey != key) {
            throw BusinessException(ErrorCode.TOKEN_INVALID, "写令牌权限不匹配")
        }
    }

    private fun parseClaims(token: String, kid: String?): Claims {
        val publicKey = jwksKeyProvider.getKey(kid)
        val parser = Jwts.parserBuilder()
            .setSigningKey(publicKey)
            .requireIssuer(authProperties.issuer)
            .setAllowedClockSkewSeconds(authProperties.clockSkewSeconds)
            .build()
        return try {
            parser.parseClaimsJws(token).body
        } catch (ex: SignatureException) {
            val refreshed = jwksKeyProvider.getKey(kid, forceRefresh = true)
            return parseClaimsWithKey(token, refreshed)
        } catch (_: ExpiredJwtException) {
            throw BusinessException(ErrorCode.TOKEN_EXPIRED)
        } catch (_: UnsupportedJwtException) {
            throw BusinessException(ErrorCode.TOKEN_INVALID)
        } catch (_: MalformedJwtException) {
            throw BusinessException(ErrorCode.TOKEN_INVALID)
        } catch (_: IllegalArgumentException) {
            throw BusinessException(ErrorCode.TOKEN_INVALID)
        }
    }

    private fun parseClaimsWithKey(token: String, key: java.security.PublicKey): Claims {
        return try {
            Jwts.parserBuilder()
                .setSigningKey(key)
                .requireIssuer(authProperties.issuer)
                .setAllowedClockSkewSeconds(authProperties.clockSkewSeconds)
                .build()
                .parseClaimsJws(token)
                .body
        } catch (_: ExpiredJwtException) {
            throw BusinessException(ErrorCode.TOKEN_EXPIRED)
        } catch (_: Exception) {
            throw BusinessException(ErrorCode.TOKEN_INVALID)
        }
    }

    private fun extractKid(token: String): String? {
        val parts = token.split('.')
        if (parts.size < 2) {
            throw BusinessException(ErrorCode.TOKEN_INVALID, "写令牌格式非法")
        }
        return try {
            val headerBytes = Decoders.BASE64URL.decode(parts[0])
            val header = objectMapper.readTree(headerBytes)
            header.path("kid").asText().ifBlank { null }
        } catch (_: Exception) {
            throw BusinessException(ErrorCode.TOKEN_INVALID, "写令牌格式非法")
        }
    }

    private fun resolvePrivateKeyPem(value: String): String {
        val trimmed = value.trim()
        if (trimmed.isBlank()) {
            throw IllegalStateException("Write token private key is missing")
        }
        val resource = resolveResource(trimmed)
        return if (resource != null && resource.exists()) {
            resource.inputStream.use { it.readBytes().toString(StandardCharsets.UTF_8) }
        } else {
            trimmed
        }
    }

    private fun resolveResource(value: String): Resource? {
        if (value.startsWith("classpath:") || value.startsWith("file:")) {
            return resourceLoader.getResource(value)
        }
        val pathResource = resourceLoader.getResource("file:$value")
        return if (pathResource.exists()) pathResource else null
    }

    private fun parsePrivateKey(pem: String): PrivateKey {
        val sanitized = pem
            .replace("-----BEGIN PRIVATE KEY-----", "")
            .replace("-----END PRIVATE KEY-----", "")
            .replace("\r", "")
            .replace("\n", "")
            .trim()
        val bytes = java.util.Base64.getDecoder().decode(sanitized)
        val spec = PKCS8EncodedKeySpec(bytes)
        return KeyFactory.getInstance("RSA").generatePrivate(spec)
    }
}
