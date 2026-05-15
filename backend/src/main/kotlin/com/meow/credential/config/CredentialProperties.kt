package com.meow.credential.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "meow.credential")
data class CredentialProperties(
    val issuer: String = "meow-credential",
    val keyId: String = "credential-key-1",
    val privateKeyPem: String = "",
    val privateKeyPassphrase: String = "",
    val defaultExpireSeconds: Long = 900,
    val minExpireSeconds: Long = 30,
    val maxExpireSeconds: Long = 604800,
    val clockSkewSeconds: Long = 5,
)
