package com.meow.auth.fixture

import com.meow.auth.entity.Auth
import com.meow.auth.entity.Session
import com.meow.auth.entity.User
import com.meow.auth.enums.UserRole
import com.meow.auth.enums.UserStatus
import com.meow.gateway.internal.mapper.identity.AuthMapper
import com.meow.gateway.internal.mapper.identity.SessionMapper
import com.meow.gateway.internal.mapper.identity.UserMapper
import com.meow.common.fixture.TestUserFixture
import com.meow.common.util.PasswordUtil
import com.meow.common.util.TokenHashUtil
import org.springframework.stereotype.Component
import java.time.LocalDateTime
import java.util.UUID

@Component
class AuthTestDataFactory(
    private val userMapper: UserMapper,
    private val authMapper: AuthMapper,
    private val sessionMapper: SessionMapper,
    private val passwordUtil: PasswordUtil,
) {

    fun registerRequest(username: String, nickname: String, email: String, password: String): Map<String, Any> = mapOf(
        "username" to username,
        "nickname" to nickname,
        "email" to email,
        "password" to password,
    )

    fun loginRequest(account: String, password: String): Map<String, Any> = mapOf(
        "account" to account,
        "password" to password,
    )

    fun refreshRequest(refreshToken: String): Map<String, Any> = mapOf("refreshToken" to refreshToken)

    fun logoutRequest(refreshToken: String): Map<String, Any> = mapOf("refreshToken" to refreshToken)

    fun createDefaultAuthDataset() {
        createUserWithPassword(
            username = TestUserFixture.ACTIVE_USERNAME,
            nickname = "Active User",
            email = TestUserFixture.ACTIVE_EMAIL,
            password = TestUserFixture.DEFAULT_PASSWORD,
            status = UserStatus.ACTIVE.name,
        )
        createUserWithPassword(
            username = TestUserFixture.DISABLED_USERNAME,
            nickname = "Disabled User",
            email = "disabled_user@example.com",
            password = TestUserFixture.DEFAULT_PASSWORD,
            status = UserStatus.DISABLED.name,
        )
        createUserWithPassword(
            username = TestUserFixture.BANNED_USERNAME,
            nickname = "Banned User",
            email = "banned_user@example.com",
            password = TestUserFixture.DEFAULT_PASSWORD,
            status = UserStatus.BANNED.name,
        )
        createUserWithPassword(
            username = TestUserFixture.LOCKED_USERNAME,
            nickname = "Locked User",
            email = "locked_user@example.com",
            password = TestUserFixture.DEFAULT_PASSWORD,
            status = UserStatus.ACTIVE.name,
            lockMinutes = 30,
            loginFailCount = 4,
        )
    }

    fun createUserWithPassword(
        username: String,
        nickname: String,
        email: String,
        password: String,
        status: String = UserStatus.ACTIVE.name,
        role: String = UserRole.USER.name,
        lockMinutes: Long? = null,
        loginFailCount: Int = 0,
    ): User {
        val now = LocalDateTime.now()
        val user = User(
            username = username,
            nickname = nickname,
            email = email,
            role = role,
            status = status,
            level = 1,
            createdAt = now,
            updatedAt = now,
        )
        userMapper.insert(user)

        val auth = Auth(
            userId = user.id!!,
            passwordHash = passwordUtil.encode(password),
            passwordUpdatedAt = now,
            loginFailCount = loginFailCount,
            lockedUntil = lockMinutes?.let { now.plusMinutes(it) },
            createdAt = now,
            updatedAt = now,
        )
        authMapper.insert(auth)
        return user
    }

    fun createSession(
        userId: Long,
        refreshToken: String,
        jti: UUID,
        expiresAt: LocalDateTime,
        revoked: Boolean,
    ): Session {
        val now = LocalDateTime.now()
        val session = Session(
            userId = userId,
            refreshTokenHash = TokenHashUtil.sha256(refreshToken),
            jti = jti,
            revoked = revoked,
            revokedAt = if (revoked) now else null,
            expiresAt = expiresAt,
            createdAt = now,
            updatedAt = now,
        )
        sessionMapper.insert(session)
        return session
    }
}
