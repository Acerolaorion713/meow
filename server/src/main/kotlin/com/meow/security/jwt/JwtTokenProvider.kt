package com.meow.security.jwt

import com.meow.auth.entity.User
import com.meow.auth.enums.TokenType
import com.meow.common.exception.BusinessException
import com.meow.common.exception.ErrorCode
import io.jsonwebtoken.Claims
import io.jsonwebtoken.ExpiredJwtException
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.MalformedJwtException
import io.jsonwebtoken.SignatureAlgorithm
import io.jsonwebtoken.UnsupportedJwtException
import io.jsonwebtoken.io.Decoders
import io.jsonwebtoken.security.Keys
import io.jsonwebtoken.security.SignatureException
import org.springframework.stereotype.Component
import java.nio.charset.StandardCharsets
import java.security.Key
import java.time.Instant
import java.util.Base64
import java.util.Date
import java.util.UUID

@Component
class JwtTokenProvider(private val jwtProperties: JwtProperties) {

    private val key: Key by lazy {
        val base64Secret = Base64.getEncoder().encodeToString(jwtProperties.secret.toByteArray(StandardCharsets.UTF_8))
        val keyBytes = Decoders.BASE64.decode(base64Secret)
        Keys.hmacShaKeyFor(keyBytes)
    }

    fun generateAccessToken(user: User): String {
        val now = Instant.now()
        val expiry = now.plusSeconds(jwtProperties.accessTokenExpireSeconds)
        return Jwts.builder()
            .setIssuer(jwtProperties.issuer)
            .setSubject(user.id.toString())
            .claim("userId", user.id)
            .claim("username", user.username)
            .claim("role", user.role)
            .claim("type", TokenType.ACCESS.name)
            .setIssuedAt(Date.from(now))
            .setExpiration(Date.from(expiry))
            .signWith(key, SignatureAlgorithm.HS256)
            .compact()
    }

    fun generateRefreshToken(user: User, jti: UUID): String {
        val now = Instant.now()
        val expiry = now.plusSeconds(jwtProperties.refreshTokenExpireSeconds)
        return Jwts.builder()
            .setIssuer(jwtProperties.issuer)
            .setSubject(user.id.toString())
            .setId(jti.toString())
            .claim("userId", user.id)
            .claim("username", user.username)
            .claim("role", user.role)
            .claim("jti", jti.toString())
            .claim("type", TokenType.REFRESH.name)
            .setIssuedAt(Date.from(now))
            .setExpiration(Date.from(expiry))
            .signWith(key, SignatureAlgorithm.HS256)
            .compact()
    }

    fun parseClaims(token: String): Claims {
        try {
            return Jwts.parserBuilder()
                .setSigningKey(key)
                .build()
                .parseClaimsJws(token)
                .body
        } catch (_: ExpiredJwtException) {
            throw BusinessException(ErrorCode.TOKEN_EXPIRED)
        } catch (_: UnsupportedJwtException) {
            throw BusinessException(ErrorCode.TOKEN_INVALID)
        } catch (_: MalformedJwtException) {
            throw BusinessException(ErrorCode.TOKEN_INVALID)
        } catch (_: SignatureException) {
            throw BusinessException(ErrorCode.TOKEN_INVALID)
        } catch (_: IllegalArgumentException) {
            throw BusinessException(ErrorCode.TOKEN_INVALID)
        }
    }

    fun parseRefreshToken(token: String): Claims {
        val claims = parseClaims(token)
        if (claims["type", String::class.java] != TokenType.REFRESH.name) {
            throw BusinessException(ErrorCode.TOKEN_INVALID)
        }
        return claims
    }

    fun resolveToken(bearerToken: String?): String? {
        if (bearerToken.isNullOrBlank()) {
            return null
        }
        val prefix = "${TokenType.ACCESS.bearerValue()} "
        return if (bearerToken.startsWith(prefix)) bearerToken.removePrefix(prefix) else null
    }

    fun getAccessTokenExpireSeconds(): Long = jwtProperties.accessTokenExpireSeconds
}
