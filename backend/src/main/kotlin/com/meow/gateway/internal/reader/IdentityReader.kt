package com.meow.gateway.internal.reader

import com.meow.auth.entity.Auth
import com.meow.auth.entity.Session
import com.meow.auth.entity.User
import com.meow.auth.mapper.AuthMapper
import com.meow.auth.mapper.SessionMapper
import com.meow.auth.mapper.UserMapper
import org.springframework.stereotype.Component

@Component
class IdentityReader(
    private val userMapper: UserMapper,
    private val authMapper: AuthMapper,
    private val sessionMapper: SessionMapper,
) {
    fun findUserById(userId: Long): User? = userMapper.findById(userId)

    fun findUserByUsername(username: String): User? = userMapper.findByUsername(username)

    fun findUserByEmail(email: String): User? = userMapper.findByEmail(email)

    fun findUserByAccount(account: String): User? = userMapper.findByAccount(account)

    fun findAuthByUserId(userId: Long): Auth? = authMapper.findByUserId(userId)

    fun findSessionByRefreshTokenHash(refreshTokenHash: String): Session? = sessionMapper.findByRefreshTokenHash(refreshTokenHash)
}
