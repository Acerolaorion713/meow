package com.meow.oss.security

import com.fasterxml.jackson.databind.ObjectMapper
import com.meow.common.exception.ApiErrorCodes
import com.meow.common.exception.BusinessException
import com.meow.oss.config.StorageAuthProperties
import io.jsonwebtoken.Claims
import io.jsonwebtoken.ExpiredJwtException
import io.jsonwebtoken.JwtException
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.MalformedJwtException
import io.jsonwebtoken.UnsupportedJwtException
import io.jsonwebtoken.io.Decoders
import io.jsonwebtoken.security.SignatureException
import org.springframework.stereotype.Component

@Component
class OssWriteTokenVerifier(
    private val authProperties: StorageAuthProperties,
    private val jwksKeyProvider: JwksKeyProvider,
    private val objectMapper: ObjectMapper,
) {

    fun verifyToken(bucket: String, key: String, token: String, expectedAction: String) {
        val kid = extractKid(token)
        val claims = parseClaims(token, kid)

        val action = claims["action", String::class.java]
        val tokenBucket = claims["bucket", String::class.java]
        val tokenKey = claims["key", String::class.java]
        if (action != expectedAction || tokenBucket != bucket || tokenKey != key) {
            throw BusinessException(ApiErrorCodes.ACCESS_TOKEN_INVALID, "Write token scope does not match")
        }
    }

    private fun parseClaims(token: String, kid: String?): Claims {
        val publicKey = try {
            jwksKeyProvider.getKey(kid)
        } catch (_: BusinessException) {
            jwksKeyProvider.getKey(kid, forceRefresh = true)
        }
        val parser = Jwts.parserBuilder()
            .setSigningKey(publicKey)
            .requireIssuer(authProperties.issuer)
            .requireAudience(authProperties.audience)
            .setAllowedClockSkewSeconds(authProperties.clockSkewSeconds)
            .build()
        return try {
            parser.parseClaimsJws(token).body
        } catch (ex: SignatureException) {
            val refreshed = jwksKeyProvider.getKey(kid, forceRefresh = true)
            return parseClaimsWithKey(token, refreshed)
        } catch (_: ExpiredJwtException) {
            throw BusinessException(ApiErrorCodes.ACCESS_TOKEN_EXPIRED, "Token 已过期")
        } catch (_: UnsupportedJwtException) {
            throw BusinessException(ApiErrorCodes.ACCESS_TOKEN_INVALID, "Token 无效")
        } catch (_: MalformedJwtException) {
            throw BusinessException(ApiErrorCodes.ACCESS_TOKEN_INVALID, "Token 无效")
        } catch (_: JwtException) {
            throw BusinessException(ApiErrorCodes.ACCESS_TOKEN_INVALID, "Token 无效")
        } catch (_: IllegalArgumentException) {
            throw BusinessException(ApiErrorCodes.ACCESS_TOKEN_INVALID, "Token 无效")
        }
    }

    private fun parseClaimsWithKey(token: String, key: java.security.PublicKey): Claims {
        return try {
            Jwts.parserBuilder()
                .setSigningKey(key)
                .requireIssuer(authProperties.issuer)
                .requireAudience(authProperties.audience)
                .setAllowedClockSkewSeconds(authProperties.clockSkewSeconds)
                .build()
                .parseClaimsJws(token)
                .body
        } catch (_: ExpiredJwtException) {
            throw BusinessException(ApiErrorCodes.ACCESS_TOKEN_EXPIRED, "Token 已过期")
        } catch (_: Exception) {
            throw BusinessException(ApiErrorCodes.ACCESS_TOKEN_INVALID, "Token 无效")
        }
    }

    private fun extractKid(token: String): String? {
        val parts = token.split('.')
        if (parts.size < 2) {
            throw BusinessException(ApiErrorCodes.ACCESS_TOKEN_INVALID, "Write token format is invalid")
        }
        return try {
            val headerBytes = Decoders.BASE64URL.decode(parts[0])
            val header = objectMapper.readTree(headerBytes)
            header.path("kid").asText().ifBlank { null }
        } catch (_: Exception) {
            throw BusinessException(ApiErrorCodes.ACCESS_TOKEN_INVALID, "Write token format is invalid")
        }
    }
}
