package com.meow.oss.security

import com.fasterxml.jackson.databind.ObjectMapper
import com.meow.common.exception.ApiErrorCodes
import com.meow.common.exception.BusinessException
import com.meow.oss.config.StorageInternalAuthProperties
import io.jsonwebtoken.Claims
import io.jsonwebtoken.ExpiredJwtException
import io.jsonwebtoken.JwtException
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.MalformedJwtException
import io.jsonwebtoken.UnsupportedJwtException
import io.jsonwebtoken.io.Decoders
import io.jsonwebtoken.security.SignatureException
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component

@Component
class MediaInternalTokenVerifier(
    private val authProperties: StorageInternalAuthProperties,
    private val mediaJwksKeyProvider: MediaJwksKeyProvider,
    private val objectMapper: ObjectMapper,
) {
    private val logger = LoggerFactory.getLogger(MediaInternalTokenVerifier::class.java)

    fun verifyToken(bucket: String, key: String, token: String, expectedAction: String) {
        val kid = extractKid(token)
        val claims = parseClaims(token, kid)

        val action = claims["action", String::class.java]
        val tokenBucket = claims["bucket", String::class.java]
        val tokenKey = claims["key", String::class.java]
        val rawAudience = claims["aud"]?.toString()
        if (action != expectedAction || tokenBucket != bucket || tokenKey != key) {
            logger.warn(
                "Media internal token scope mismatch: kid={} expectedAction={} tokenAction={} expectedBucket={} tokenBucket={} expectedKey={} tokenKey={} iss={} aud={}",
                kid,
                expectedAction,
                action,
                bucket,
                tokenBucket,
                key,
                tokenKey,
                claims.issuer,
                rawAudience,
            )
            throw BusinessException(ApiErrorCodes.ACCESS_TOKEN_INVALID, "Media internal token scope does not match")
        }
    }

    private fun parseClaims(token: String, kid: String): Claims {
        val publicKey = try {
            mediaJwksKeyProvider.getKey(kid)
        } catch (_: BusinessException) {
            mediaJwksKeyProvider.getKey(kid, forceRefresh = true)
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
            logger.warn("Media internal token signature mismatch, refreshing JWKS and retrying: kid={}", kid)
            val refreshed = mediaJwksKeyProvider.getKey(kid, forceRefresh = true)
            parseClaimsWithKey(token, refreshed)
        } catch (_: ExpiredJwtException) {
            logger.warn("Media internal token expired: kid={}", kid)
            throw BusinessException(ApiErrorCodes.ACCESS_TOKEN_EXPIRED, "Token 已过期")
        } catch (_: UnsupportedJwtException) {
            logger.warn("Media internal token unsupported: kid={}", kid)
            throw BusinessException(ApiErrorCodes.ACCESS_TOKEN_INVALID, "Token 无效")
        } catch (_: MalformedJwtException) {
            logger.warn("Media internal token malformed: kid={}", kid)
            throw BusinessException(ApiErrorCodes.ACCESS_TOKEN_INVALID, "Token 无效")
        } catch (ex: JwtException) {
            logger.warn("Media internal token jwt exception: kid={} detail={}", kid, ex.message)
            throw BusinessException(ApiErrorCodes.ACCESS_TOKEN_INVALID, "Token 无效")
        } catch (_: IllegalArgumentException) {
            logger.warn("Media internal token illegal argument: kid={}", kid)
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

    private fun extractKid(token: String): String {
        val parts = token.split('.')
        if (parts.size < 2) {
            throw BusinessException(ApiErrorCodes.ACCESS_TOKEN_INVALID, "Media internal token format is invalid")
        }
        return try {
            val headerBytes = Decoders.BASE64URL.decode(parts[0])
            val header = objectMapper.readTree(headerBytes)
            header.path("kid").asText().ifBlank {
                throw BusinessException(ApiErrorCodes.ACCESS_TOKEN_INVALID, "Media internal token kid is missing")
            }
        } catch (_: BusinessException) {
            throw BusinessException(ApiErrorCodes.ACCESS_TOKEN_INVALID, "Media internal token kid is missing")
        } catch (_: Exception) {
            throw BusinessException(ApiErrorCodes.ACCESS_TOKEN_INVALID, "Media internal token format is invalid")
        }
    }
}
