package com.meow.auth.dto.response

import java.time.LocalDateTime

data class UserMeResponse(
    val id: Long,
    val username: String,
    val nickname: String,
    val email: String,
    val avatarUrl: String?,
    val role: String,
    val status: String,
    val level: Int,
    val createdAt: LocalDateTime,
)
