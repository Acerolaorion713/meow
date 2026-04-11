package com.meow.auth.service.impl

import com.meow.auth.convert.UserConvert
import com.meow.auth.dto.request.LoginRequest
import com.meow.auth.dto.request.LogoutRequest
import com.meow.auth.dto.request.RefreshTokenRequest
import com.meow.auth.dto.request.RegisterRequest
import com.meow.auth.dto.response.LoginResponse
import com.meow.auth.dto.response.RefreshTokenResponse
import com.meow.auth.entity.Auth
import com.meow.auth.entity.Session
import com.meow.auth.entity.User
import com.meow.auth.enums.TokenType
import com.meow.auth.enums.UserRole
import com.meow.auth.enums.UserStatus
import com.meow.auth.mapper.AuthMapper
import com.meow.auth.mapper.SessionMapper
import com.meow.auth.mapper.UserMapper
import com.meow.auth.service.AuthService
import com.meow.common.exception.BusinessException
import com.meow.common.exception.ErrorCode
import com.meow.common.util.PasswordUtil
import com.meow.common.util.TokenHashUtil
import com.meow.security.jwt.JwtProperties
import com.meow.security.jwt.JwtTokenProvider
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime
import java.util.UUID

@Service
class AuthServiceImpl(
    private val userMapper: UserMapper,
    private val authMapper: AuthMapper,
    private val sessionMapper: SessionMapper,
    private val passwordUtil: PasswordUtil,
    private val jwtTokenProvider: JwtTokenProvider,
    private val jwtProperties: JwtProperties,
) : AuthService {

    companion object {
        private const val MAX_LOGIN_FAIL_COUNT = 5
        private const val LOCK_MINUTES = 15L
    }

    @Transactional(rollbackFor = [Exception::class])
    override fun register(request: RegisterRequest) {
        if (userMapper.findByUsername(request.username) != null) {
            throw BusinessException(ErrorCode.USERNAME_ALREADY_EXISTS)
        }
        if (userMapper.findByEmail(request.email) != null) {
            throw BusinessException(ErrorCode.EMAIL_ALREADY_EXISTS)
        }

        val now = LocalDateTime.now()
        val user = User(
            username = request.username,
            nickname = request.nickname,
            email = request.email,
            role = UserRole.USER.name,
            status = UserStatus.ACTIVE.name,
            level = 1,
            createdAt = now,
            updatedAt = now,
        )
        userMapper.insert(user)

        val userId = user.id ?: throw BusinessException(ErrorCode.INTERNAL_SERVER_ERROR, "注册用户失败")
        val auth = Auth(
            userId = userId,
            passwordHash = passwordUtil.encode(request.password),
            passwordUpdatedAt = now,
            loginFailCount = 0,
            createdAt = now,
            updatedAt = now,
        )
        authMapper.insert(auth)
    }

    @Transactional(rollbackFor = [Exception::class], noRollbackFor = [BusinessException::class])
    override fun login(request: LoginRequest): LoginResponse {
        val user = userMapper.findByAccount(request.account)
            ?: throw BusinessException(ErrorCode.ACCOUNT_OR_PASSWORD_ERROR)
        validateUserStatus(user)

        val auth = authMapper.findByUserId(user.id!!)
            ?: throw BusinessException(ErrorCode.AUTH_RECORD_NOT_FOUND)

        val now = LocalDateTime.now()
        val lockedUntil = auth.lockedUntil
        if (lockedUntil != null && lockedUntil.isAfter(now)) {
            throw BusinessException(ErrorCode.ACCOUNT_LOCKED, "账号已锁定，请于 $lockedUntil 后重试")
        }

        if (!passwordUtil.matches(request.password, auth.passwordHash)) {
            handleLoginFail(auth, now)
            throw BusinessException(ErrorCode.ACCOUNT_OR_PASSWORD_ERROR)
        }

        val updatedAuth = auth.copy(
            loginFailCount = 0,
            lockedUntil = null,
            lastLoginAt = now,
            updatedAt = now,
        )
        authMapper.updateById(updatedAuth)

        val jti = UUID.randomUUID()
        val accessToken = jwtTokenProvider.generateAccessToken(user)
        val refreshToken = jwtTokenProvider.generateRefreshToken(user, jti)

        val userId = user.id ?: throw BusinessException(ErrorCode.INTERNAL_SERVER_ERROR, "用户 ID 缺失")
        sessionMapper.insert(
            Session(
                userId = userId,
                refreshTokenHash = TokenHashUtil.sha256(refreshToken),
                jti = jti,
                revoked = false,
                expiresAt = now.plusSeconds(jwtProperties.refreshTokenExpireSeconds),
                createdAt = now,
                updatedAt = now,
            ),
        )

        return LoginResponse(
            accessToken = accessToken,
            refreshToken = refreshToken,
            tokenType = TokenType.ACCESS.bearerValue(),
            expiresIn = jwtTokenProvider.getAccessTokenExpireSeconds(),
            user = UserConvert.toUserMeResponse(user),
        )
    }

    @Transactional(rollbackFor = [Exception::class])
    override fun refreshToken(request: RefreshTokenRequest): RefreshTokenResponse {
        val claims = jwtTokenProvider.parseRefreshToken(request.refreshToken)
        val tokenHash = TokenHashUtil.sha256(request.refreshToken)
        val session = sessionMapper.findByRefreshTokenHash(tokenHash)
            ?: throw BusinessException(ErrorCode.SESSION_INVALID)

        if (session.revoked) {
            throw BusinessException(ErrorCode.SESSION_INVALID)
        }
        val now = LocalDateTime.now()
        if (session.expiresAt.isBefore(now)) {
            throw BusinessException(ErrorCode.TOKEN_EXPIRED)
        }

        val claimJti = claims["jti", String::class.java]
        if (claimJti == null || session.jti.toString() != claimJti) {
            throw BusinessException(ErrorCode.SESSION_INVALID)
        }

        val userId = claims["userId", Number::class.java]?.toLong()
            ?: throw BusinessException(ErrorCode.TOKEN_INVALID)
        val user = userMapper.findById(userId) ?: throw BusinessException(ErrorCode.USER_NOT_FOUND)
        validateUserStatus(user)

        sessionMapper.updateById(
            session.copy(
                lastUsedAt = now,
                updatedAt = now,
            ),
        )

        return RefreshTokenResponse(
            accessToken = jwtTokenProvider.generateAccessToken(user),
            tokenType = TokenType.ACCESS.bearerValue(),
            expiresIn = jwtTokenProvider.getAccessTokenExpireSeconds(),
        )
    }

    @Transactional(rollbackFor = [Exception::class])
    override fun logout(request: LogoutRequest) {
        val tokenHash = TokenHashUtil.sha256(request.refreshToken)
        val session = sessionMapper.findByRefreshTokenHash(tokenHash) ?: return
        if (!session.revoked) {
            val now = LocalDateTime.now()
            sessionMapper.updateById(
                session.copy(
                    revoked = true,
                    revokedAt = now,
                    updatedAt = now,
                ),
            )
        }
    }

    private fun handleLoginFail(auth: Auth, now: LocalDateTime) {
        val failCount = auth.loginFailCount + 1
        val nextAuth = auth.copy(
            loginFailCount = failCount,
            lockedUntil = if (failCount >= MAX_LOGIN_FAIL_COUNT) now.plusMinutes(LOCK_MINUTES) else auth.lockedUntil,
            updatedAt = now,
        )
        authMapper.updateById(nextAuth)
    }

    private fun validateUserStatus(user: User) {
        if (user.status != UserStatus.ACTIVE.name) {
            throw BusinessException(ErrorCode.USER_STATUS_INVALID, "当前用户状态为 ${user.status}，不可登录")
        }
    }
}
