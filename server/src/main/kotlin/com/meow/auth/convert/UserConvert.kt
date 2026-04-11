package com.meow.auth.convert

import com.meow.auth.dto.response.UserMeResponse
import com.meow.auth.entity.User

object UserConvert {
    fun toUserMeResponse(user: User): UserMeResponse = UserMeResponse(
        id = user.id ?: 0L,
        username = user.username,
        nickname = user.nickname,
        email = user.email,
        avatarUrl = user.avatarUrl,
        role = user.role,
        status = user.status,
        level = user.level,
        createdAt = user.createdAt,
    )
}
