package com.meow.gateway.repository

import com.meow.auth.entity.Auth
import com.meow.auth.entity.Session
import com.meow.auth.entity.User
import com.meow.auth.mapper.AuthMapper
import com.meow.auth.mapper.SessionMapper
import com.meow.auth.mapper.UserMapper
import org.springframework.stereotype.Component

@Component
class IdentityRepository(
    private val userMapper: UserMapper,
    private val authMapper: AuthMapper,
    private val sessionMapper: SessionMapper,
) {
    fun createUser(user: User): Int = userMapper.insert(user)

    fun createAuth(auth: Auth): Int = authMapper.insert(auth)

    fun updateAuth(auth: Auth): Int = authMapper.updateById(auth)

    fun createSession(session: Session): Int = sessionMapper.insert(session)

    fun updateSession(session: Session): Int = sessionMapper.updateById(session)
}
