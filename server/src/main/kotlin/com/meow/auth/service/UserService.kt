package com.meow.auth.service

import com.meow.auth.dto.response.UserMeResponse
import com.meow.auth.entity.User

interface UserService {
    fun findById(userId: Long): User?

    fun findByUsername(username: String): User?

    fun findByEmail(email: String): User?

    fun findByAccount(account: String): User?

    fun getCurrentUserInfo(): UserMeResponse
}
