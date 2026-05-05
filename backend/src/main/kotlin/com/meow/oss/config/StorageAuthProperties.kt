package com.meow.oss.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "meow.storage.auth")
data class StorageAuthProperties(
    val issuer: String,
    val keyId: String,
    val jwksUrl: String,
    val privateKeyPem: String,
    val jwksCacheSeconds: Long = 300,
    val clockSkewSeconds: Long = 5,
)
