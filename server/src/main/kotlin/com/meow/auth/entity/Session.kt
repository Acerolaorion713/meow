package com.meow.auth.entity

import java.time.LocalDateTime
import java.util.UUID

data class Session(
    var id: Long? = null,
    var userId: Long = 0,
    var refreshTokenHash: String = "",
    var jti: UUID = UUID.randomUUID(),
    var revoked: Boolean = false,
    var revokedAt: LocalDateTime? = null,
    var expiresAt: LocalDateTime = LocalDateTime.now(),
    var lastUsedAt: LocalDateTime? = null,
    var createdAt: LocalDateTime = LocalDateTime.now(),
    var updatedAt: LocalDateTime = LocalDateTime.now(),
)
