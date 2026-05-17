package com.meow.oss.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "meow.storage.auth")
data class StorageAuthProperties(
    val issuer: String,
    val audience: String = "meow-oss",
    val jwksUrl: String,
    val jwksCacheSeconds: Long = 300,
    val jwksConnectTimeoutMillis: Int = 3000,
    val jwksReadTimeoutMillis: Int = 3000,
    val clockSkewSeconds: Long = 5,
)
