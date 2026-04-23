package com.meow.auth.entity

import java.time.LocalDateTime

data class Auth(
    var id: Long? = null,
    var userId: Long = 0,
    var passwordHash: String = "",
    var passwordUpdatedAt: LocalDateTime = LocalDateTime.now(),
    var lastLoginAt: LocalDateTime? = null,
    var loginFailCount: Int = 0,
    var lockedUntil: LocalDateTime? = null,
    var createdAt: LocalDateTime = LocalDateTime.now(),
    var updatedAt: LocalDateTime = LocalDateTime.now(),
)
