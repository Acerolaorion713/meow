package com.meow.auth.entity

import java.time.LocalDateTime

data class User(
    var id: Long? = null,
    var username: String = "",
    var nickname: String = "",
    var email: String = "",
    var avatarUrl: String? = null,
    var profileBackgroundUrl: String? = null,
    var role: String = "",
    var status: String = "",
    var level: Int = 1,
    var createdAt: LocalDateTime = LocalDateTime.now(),
    var updatedAt: LocalDateTime = LocalDateTime.now(),
)
