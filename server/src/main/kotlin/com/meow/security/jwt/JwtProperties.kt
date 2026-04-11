package com.meow.security.jwt

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "jwt")
data class JwtProperties(
    val issuer: String,
    val secret: String,
    val accessTokenExpireSeconds: Long,
    val refreshTokenExpireSeconds: Long,
)
