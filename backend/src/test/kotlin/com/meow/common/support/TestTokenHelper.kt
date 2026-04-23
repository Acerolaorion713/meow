package com.meow.common.support

import com.meow.auth.entity.User
import com.meow.auth.enums.TokenType
import com.meow.security.jwt.JwtProperties
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.SignatureAlgorithm
import io.jsonwebtoken.io.Decoders
import io.jsonwebtoken.security.Keys
import org.springframework.stereotype.Component
import java.nio.charset.StandardCharsets
import java.security.Key
import java.time.Instant
import java.util.Base64
import java.util.Date
import java.util.UUID

@Component
class TestTokenHelper(private val jwtProperties: JwtProperties) {

    private val key: Key by lazy {
        val base64Secret = Base64.getEncoder().encodeToString(jwtProperties.secret.toByteArray(StandardCharsets.UTF_8))
        val keyBytes = Decoders.BASE64.decode(base64Secret)
        Keys.hmacShaKeyFor(keyBytes)
    }

    fun createAccessToken(user: User, expireSeconds: Long): String {
        val now = Instant.now()
        return Jwts.builder()
            .setIssuer(jwtProperties.issuer)
            .setSubject(user.id.toString())
            .claim("userId", user.id)
            .claim("username", user.username)
            .claim("role", user.role)
            .claim("type", TokenType.ACCESS.name)
            .setIssuedAt(Date.from(now))
            .setExpiration(Date.from(now.plusSeconds(expireSeconds)))
            .signWith(key, SignatureAlgorithm.HS256)
            .compact()
    }

    fun createExpiredAccessToken(user: User): String = createAccessToken(user, -60)

    fun createRefreshToken(user: User, jti: UUID, expireSeconds: Long): String {
        val now = Instant.now()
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
            .setExpiration(Date.from(now.plusSeconds(expireSeconds)))
            .signWith(key, SignatureAlgorithm.HS256)
            .compact()
    }

    fun createExpiredRefreshToken(user: User, jti: UUID): String = createRefreshToken(user, jti, -60)

    fun bearer(accessToken: String): String = "Bearer $accessToken"
}
