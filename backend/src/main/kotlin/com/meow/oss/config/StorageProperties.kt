package com.meow.oss.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "meow.storage.local")
data class StorageProperties(
    val basePath: String,
    val tempPath: String,
    val tokenSecret: String,
    val writeTokenExpireSeconds: Long,
    val readSignExpireSeconds: Long,
    val multipartPartSize: Long = 104857600L,
    val multipartMinPartSize: Long = 104857600L,
    val multipartMaxPartCount: Int = 10000,
    val gcEnabled: Boolean = true,
    val gcFixedDelaySeconds: Long = 21600,
    val gcInitialDelaySeconds: Long = 600,
)
