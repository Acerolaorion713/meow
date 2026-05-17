package com.meow.oss.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "meow.storage.internal-auth")
data class StorageInternalAuthProperties(
    val issuer: String = "meow-media",
    val audience: String = "meow-oss-internal",
    val jwksUrl: String,
    val jwksCacheSeconds: Long = 300,
    val jwksConnectTimeoutMillis: Int = 3000,
    val jwksReadTimeoutMillis: Int = 3000,
    val clockSkewSeconds: Long = 5,
) {
    init {
        require(jwksCacheSeconds in 5..86400) { "meow.storage.internal-auth.jwks-cache-seconds must be in 5..86400" }
    }
}
