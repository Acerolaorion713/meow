package com.meow.oss.security

import com.fasterxml.jackson.databind.ObjectMapper
import com.meow.common.exception.BusinessException
import com.meow.common.exception.ErrorCode
import com.meow.oss.config.StorageInternalAuthProperties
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
class MediaInternalTokenVerifier(
    private val authProperties: StorageInternalAuthProperties,
    private val mediaJwksKeyProvider: MediaJwksKeyProvider,
    private val objectMapper: ObjectMapper,
) {

    fun verifyToken(bucket: String, key: String, token: String, expectedAction: String) {
        val kid = extractKid(token)
        val claims = parseClaims(token, kid)

        val action = claims["action", String::class.java]
        val tokenBucket = claims["bucket", String::class.java]
        val tokenKey = claims["key", String::class.java]
        if (action != expectedAction || tokenBucket != bucket || tokenKey != key) {
            throw BusinessException(ErrorCode.TOKEN_INVALID, "Media internal token scope does not match")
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
            val refreshed = mediaJwksKeyProvider.getKey(kid, forceRefresh = true)
            parseClaimsWithKey(token, refreshed)
        } catch (_: ExpiredJwtException) {
            throw BusinessException(ErrorCode.TOKEN_EXPIRED)
        } catch (_: UnsupportedJwtException) {
            throw BusinessException(ErrorCode.TOKEN_INVALID)
        } catch (_: MalformedJwtException) {
            throw BusinessException(ErrorCode.TOKEN_INVALID)
        } catch (_: JwtException) {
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
                .requireAudience(authProperties.audience)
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

    private fun extractKid(token: String): String {
        val parts = token.split('.')
        if (parts.size < 2) {
            throw BusinessException(ErrorCode.TOKEN_INVALID, "Media internal token format is invalid")
        }
        return try {
            val headerBytes = Decoders.BASE64URL.decode(parts[0])
            val header = objectMapper.readTree(headerBytes)
            header.path("kid").asText().ifBlank {
                throw BusinessException(ErrorCode.TOKEN_INVALID, "Media internal token kid is missing")
            }
        } catch (_: BusinessException) {
            throw BusinessException(ErrorCode.TOKEN_INVALID, "Media internal token kid is missing")
        } catch (_: Exception) {
            throw BusinessException(ErrorCode.TOKEN_INVALID, "Media internal token format is invalid")
        }
    }
}
