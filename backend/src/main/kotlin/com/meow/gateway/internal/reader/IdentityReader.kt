package com.meow.gateway.internal.reader

import com.meow.gateway.internal.mapper.identity.AuthMapper
import com.meow.gateway.internal.mapper.identity.SessionMapper
import com.meow.gateway.internal.mapper.identity.UserMapper
import com.meow.gateway.query.LoginCredentialSnapshot
import com.meow.gateway.query.RefreshSessionSnapshot
import com.meow.gateway.query.UserAccountSnapshot
import org.springframework.stereotype.Component

@Component
class IdentityReader(
    private val userMapper: UserMapper,
    private val authMapper: AuthMapper,
    private val sessionMapper: SessionMapper,
) {
    fun findUserById(userId: Long): UserAccountSnapshot? = userMapper.findById(userId)?.toUserAccountSnapshot()

    fun findUserByUsername(username: String): UserAccountSnapshot? = userMapper.findByUsername(username)?.toUserAccountSnapshot()

    fun findUserByEmail(email: String): UserAccountSnapshot? = userMapper.findByEmail(email)?.toUserAccountSnapshot()

    fun findUserByAccount(account: String): UserAccountSnapshot? = userMapper.findByAccount(account)?.toUserAccountSnapshot()

    fun findUsersByIds(userIds: Set<Long>): Map<Long, UserAccountSnapshot> {
        if (userIds.isEmpty()) return emptyMap()
        return userMapper.findByIds(userIds.toList())
            .map { it.toUserAccountSnapshot() }
            .associateBy { it.userId }
    }

    fun findLoginCredentialByUserId(userId: Long): LoginCredentialSnapshot? =
        authMapper.findByUserId(userId)?.let {
            LoginCredentialSnapshot(
                userId = it.userId,
                passwordHash = it.passwordHash,
                loginFailCount = it.loginFailCount,
                lockedUntil = it.lockedUntil,
            )
        }

    fun findRefreshSessionByTokenHash(refreshTokenHash: String): RefreshSessionSnapshot? =
        sessionMapper.findByRefreshTokenHash(refreshTokenHash)?.let {
            val sessionId = requireNotNull(it.id) { "session id is required" }
            RefreshSessionSnapshot(
                sessionId = sessionId,
                userId = it.userId,
                refreshTokenHash = it.refreshTokenHash,
                jti = it.jti,
                revoked = it.revoked,
                expiresAt = it.expiresAt,
            )
        }

    private fun com.meow.auth.entity.User.toUserAccountSnapshot(): UserAccountSnapshot {
        val resolvedId = requireNotNull(id) { "user id is required" }
        return UserAccountSnapshot(
            userId = resolvedId,
            username = username,
            nickname = nickname,
            email = email,
            avatarUrl = avatarUrl,
            profileBackgroundUrl = profileBackgroundUrl,
            role = role,
            status = status,
            level = level,
            createdAt = createdAt,
            updatedAt = updatedAt,
        )
    }
}
