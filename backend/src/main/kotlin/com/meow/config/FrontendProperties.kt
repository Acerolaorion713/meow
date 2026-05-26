package com.meow.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "meow.frontend")
data class FrontendProperties(
    val enabled: Boolean = false,
    val distPath: String = "",
)
