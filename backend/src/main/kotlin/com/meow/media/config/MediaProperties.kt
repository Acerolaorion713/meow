package com.meow.media.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "meow.media")
data class MediaProperties(
    val enabled: Boolean = false,
    val socketPath: String = ".runtime/sockets/media.sock",
    val connectTimeoutMs: Long = 1000,
    val readTimeoutMs: Long = 30000,
    val maxFrameBytes: Int = 4 * 1024 * 1024,
) {
    init {
        require(connectTimeoutMs > 0) { "connectTimeoutMs must be positive" }
        require(readTimeoutMs > 0) { "readTimeoutMs must be positive" }
        require(maxFrameBytes > 0) { "maxFrameBytes must be positive" }
    }
}

@ConfigurationProperties(prefix = "meow.media.sync")
data class MediaSyncProperties(
    val enabled: Boolean = false,
    val fixedDelayMs: Long = 30000,
    val batchSize: Int = 50,
) {
    init {
        require(fixedDelayMs > 0) { "fixedDelayMs must be positive" }
        require(batchSize in 1..200) { "batchSize must be between 1 and 200" }
    }
}
