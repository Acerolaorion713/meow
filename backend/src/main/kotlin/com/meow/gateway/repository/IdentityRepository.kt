package com.meow.gateway.repository

import com.meow.auth.entity.Auth
import com.meow.auth.entity.Session
import com.meow.auth.entity.User
import com.meow.gateway.internal.mapper.identity.AuthMapper
import com.meow.gateway.internal.mapper.identity.SessionMapper
import com.meow.gateway.internal.mapper.identity.UserMapper
import org.springframework.stereotype.Component
import java.time.LocalDateTime

@Component
class IdentityRepository(
    private val userMapper: UserMapper,
    private val authMapper: AuthMapper,
    private val sessionMapper: SessionMapper,
) {
    fun findAuthByUserId(userId: Long): Auth? = authMapper.findByUserId(userId)

    fun findSessionById(sessionId: Long): Session? = sessionMapper.findById(sessionId)

    fun findUserById(userId: Long): User? = userMapper.findById(userId)

    fun createUser(user: User): Int = userMapper.insert(user)

    fun createAuth(auth: Auth): Int = authMapper.insert(auth)

    fun updateAuth(auth: Auth): Int = authMapper.updateById(auth)

    fun createSession(session: Session): Int = sessionMapper.insert(session)

    fun updateSession(session: Session): Int = sessionMapper.updateById(session)

    fun revokeActiveSessionsByUserId(userId: Long, revokedAt: LocalDateTime): Int =
        sessionMapper.revokeActiveByUserId(userId, revokedAt)

    fun updateUserAvatar(userId: Long, avatarUrl: String): Int = userMapper.updateAvatar(userId, avatarUrl)

    fun updateUserProfile(
        userId: Long,
        nickname: String,
        avatarUrl: String?,
        hasProfileBackgroundUrl: Boolean,
        profileBackgroundUrl: String?,
    ): Int = userMapper.updateProfile(userId, nickname, avatarUrl, hasProfileBackgroundUrl, profileBackgroundUrl)

    fun updateUserStatus(userId: Long, status: String): Int = userMapper.updateStatus(userId, status)
}
