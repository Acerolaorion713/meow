package com.meow.bootstrap

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "meow.bootstrap.admin")
data class AdminBootstrapProperties(
    var enabled: Boolean = false,
    var username: String = "admin",
    var email: String = "admin@example.com",
    var nickname: String = "Admin",
    var password: String = "",
)
