package com.meow.auth.service.impl

import com.meow.auth.convert.UserConvert
import com.meow.auth.dto.request.LoginRequest
import com.meow.auth.dto.request.LogoutRequest
import com.meow.auth.dto.request.RefreshTokenRequest
import com.meow.auth.dto.request.RegisterRequest
import com.meow.auth.dto.response.LoginResponse
import com.meow.auth.dto.response.RefreshTokenResponse
import com.meow.auth.entity.User
import com.meow.auth.enums.TokenType
import com.meow.auth.enums.UserRole
import com.meow.auth.enums.UserStatus
import com.meow.auth.service.AuthService
import com.meow.common.exception.ApiErrorCodes
import com.meow.common.exception.BusinessException
import com.meow.common.util.PasswordUtil
import com.meow.common.util.TokenHashUtil
import com.meow.gateway.DataGateway
import com.meow.gateway.query.FindLoginCredentialByUserIdQuery
import com.meow.gateway.query.FindRefreshSessionByTokenHashQuery
import com.meow.gateway.query.FindUserByAccountQuery
import com.meow.gateway.query.FindUserByEmailQuery
import com.meow.gateway.query.FindUserByIdQuery
import com.meow.gateway.query.FindUserByUsernameQuery
import com.meow.gateway.query.UserAccountSnapshot
import com.meow.gateway.query.findLoginCredentialByUserId
import com.meow.gateway.query.findRefreshSessionByTokenHash
import com.meow.gateway.query.findUserByAccount
import com.meow.gateway.query.findUserByEmail
import com.meow.gateway.query.findUserById
import com.meow.gateway.query.findUserByUsername
import com.meow.gateway.transaction.CreateSessionCommand
import com.meow.gateway.transaction.CreateSessionResult
import com.meow.gateway.transaction.CreateUserWithAuthCommand
import com.meow.gateway.transaction.CreateUserWithAuthResult
import com.meow.gateway.transaction.MarkSessionUsedCommand
import com.meow.gateway.transaction.MarkSessionUsedResult
import com.meow.gateway.transaction.RecordLoginFailureCommand
import com.meow.gateway.transaction.RecordLoginFailureResult
import com.meow.gateway.transaction.RecordLoginSuccessCommand
import com.meow.gateway.transaction.RecordLoginSuccessResult
import com.meow.gateway.transaction.RevokeSessionCommand
import com.meow.gateway.transaction.RevokeSessionResult
import com.meow.gateway.transaction.createSession
import com.meow.gateway.transaction.createUserWithAuth
import com.meow.gateway.transaction.markSessionUsed
import com.meow.gateway.transaction.recordLoginFailure
import com.meow.gateway.transaction.recordLoginSuccess
import com.meow.gateway.transaction.revokeSession
import com.meow.security.jwt.JwtProperties
import com.meow.security.jwt.JwtTokenProvider
import org.springframework.stereotype.Service
import java.time.LocalDateTime
import java.util.UUID

@Service
class AuthServiceImpl(
    private val dataGateway: DataGateway,
    private val passwordUtil: PasswordUtil,
    private val jwtTokenProvider: JwtTokenProvider,
    private val jwtProperties: JwtProperties,
) : AuthService {

    companion object {
        private const val MAX_LOGIN_FAIL_COUNT = 5
        private const val LOCK_MINUTES = 15L
    }

    override fun register(request: RegisterRequest) {
        if (dataGateway.query.findUserByUsername(FindUserByUsernameQuery(request.username)) != null) {
            throw BusinessException(ApiErrorCodes.USERNAME_ALREADY_EXISTS, "用户名已存在")
        }
        if (dataGateway.query.findUserByEmail(FindUserByEmailQuery(request.email)) != null) {
            throw BusinessException(ApiErrorCodes.EMAIL_ALREADY_EXISTS, "邮箱已存在")
        }

        validatePasswordComplexity(request.password)
        val passwordHash = passwordUtil.encode(request.password)
        when (
            val result = dataGateway.transaction.createUserWithAuth(
                CreateUserWithAuthCommand(
                    username = request.username,
                    nickname = request.nickname,
                    email = request.email,
                    role = UserRole.USER.name,
                    status = UserStatus.ACTIVE.name,
                    level = 1,
                    passwordHash = passwordHash,
                ),
            )
        ) {
            is CreateUserWithAuthResult.Created -> Unit
            CreateUserWithAuthResult.UserIdMissing -> throw BusinessException(ApiErrorCodes.INTERNAL_SERVER_ERROR, "注册用户失败")
        }
    }

    override fun login(request: LoginRequest): LoginResponse {
        val user = dataGateway.query.findUserByAccount(FindUserByAccountQuery(request.account))
            ?: throw BusinessException(ApiErrorCodes.ACCOUNT_OR_PASSWORD_ERROR, "账号或密码错误")
        validateUserStatus(user)

        val credential = dataGateway.query.findLoginCredentialByUserId(FindLoginCredentialByUserIdQuery(user.userId))
            ?: throw BusinessException(ApiErrorCodes.NOT_FOUND, "认证信息不存在")

        val now = LocalDateTime.now()
        val lockedUntil = credential.lockedUntil
        if (lockedUntil != null && lockedUntil.isAfter(now)) {
            throw BusinessException(ApiErrorCodes.ACCOUNT_LOCKED, "账号已锁定，请于 $lockedUntil 后重试")
        }

        if (!passwordUtil.matches(request.password, credential.passwordHash)) {
            when (
                dataGateway.transaction.recordLoginFailure(
                    RecordLoginFailureCommand(
                        userId = user.userId,
                        failedAt = now,
                        maxLoginFailCount = MAX_LOGIN_FAIL_COUNT,
                        lockMinutes = LOCK_MINUTES,
                    ),
                )
            ) {
                is RecordLoginFailureResult.Recorded -> Unit
                RecordLoginFailureResult.AuthNotFound -> throw BusinessException(ApiErrorCodes.NOT_FOUND, "认证信息不存在")
            }
            throw BusinessException(ApiErrorCodes.ACCOUNT_OR_PASSWORD_ERROR, "账号或密码错误")
        }

        when (dataGateway.transaction.recordLoginSuccess(RecordLoginSuccessCommand(userId = user.userId, loginAt = now))) {
            RecordLoginSuccessResult.Recorded -> Unit
            RecordLoginSuccessResult.AuthNotFound -> throw BusinessException(ApiErrorCodes.NOT_FOUND, "认证信息不存在")
        }

        val jwtUser = user.toJwtUser()
        val jti = UUID.randomUUID()
        val accessToken = jwtTokenProvider.generateAccessToken(jwtUser)
        val refreshToken = jwtTokenProvider.generateRefreshToken(jwtUser, jti)

        when (
            dataGateway.transaction.createSession(
                CreateSessionCommand(
                    userId = user.userId,
                    refreshTokenHash = TokenHashUtil.sha256(refreshToken),
                    jti = jti,
                    expiresAt = now.plusSeconds(jwtProperties.refreshTokenExpireSeconds),
                ),
            )
        ) {
            is CreateSessionResult.Created -> Unit
            CreateSessionResult.SessionIdMissing -> throw BusinessException(ApiErrorCodes.INTERNAL_SERVER_ERROR, "创建会话失败")
        }

        return LoginResponse(
            accessToken = accessToken,
            refreshToken = refreshToken,
            tokenType = TokenType.ACCESS.bearerValue(),
            expiresIn = jwtTokenProvider.getAccessTokenExpireSeconds(),
            user = UserConvert.toUserMeResponse(jwtUser),
        )
    }

    override fun refreshToken(request: RefreshTokenRequest): RefreshTokenResponse {
        val claims = jwtTokenProvider.parseRefreshToken(request.refreshToken)
        val tokenHash = TokenHashUtil.sha256(request.refreshToken)
        val session = dataGateway.query.findRefreshSessionByTokenHash(FindRefreshSessionByTokenHashQuery(tokenHash))
            ?: throw BusinessException(ApiErrorCodes.SESSION_INVALID, "会话无效或已登出")

        if (session.revoked) {
            throw BusinessException(ApiErrorCodes.SESSION_INVALID, "会话无效或已登出")
        }
        val now = LocalDateTime.now()
        if (session.expiresAt.isBefore(now)) {
            throw BusinessException(ApiErrorCodes.ACCESS_TOKEN_EXPIRED, "Token 已过期")
        }

        val claimJti = claims["jti", String::class.java]
        if (claimJti == null || session.jti.toString() != claimJti) {
            throw BusinessException(ApiErrorCodes.SESSION_INVALID, "会话无效或已登出")
        }

        val userId = claims["userId", Number::class.java]?.toLong()
            ?: throw BusinessException(ApiErrorCodes.ACCESS_TOKEN_INVALID, "Token 无效")
        if (session.userId != userId) {
            throw BusinessException(ApiErrorCodes.SESSION_INVALID, "会话无效或已登出")
        }
        val user = dataGateway.query.findUserById(FindUserByIdQuery(userId)) ?: throw BusinessException(ApiErrorCodes.NOT_FOUND, "用户不存在")
        validateUserStatus(user)

        when (
            dataGateway.transaction.markSessionUsed(
                MarkSessionUsedCommand(
                    sessionId = session.sessionId,
                    usedAt = now,
                ),
            )
        ) {
            MarkSessionUsedResult.Updated -> Unit
            MarkSessionUsedResult.SessionNotFound -> throw BusinessException(ApiErrorCodes.SESSION_INVALID, "会话无效或已登出")
        }

        return RefreshTokenResponse(
            accessToken = jwtTokenProvider.generateAccessToken(user.toJwtUser()),
            tokenType = TokenType.ACCESS.bearerValue(),
            expiresIn = jwtTokenProvider.getAccessTokenExpireSeconds(),
        )
    }

    override fun logout(request: LogoutRequest) {
        val tokenHash = TokenHashUtil.sha256(request.refreshToken)
        val session = dataGateway.query.findRefreshSessionByTokenHash(FindRefreshSessionByTokenHashQuery(tokenHash)) ?: return
        when (
            dataGateway.transaction.revokeSession(
                RevokeSessionCommand(
                    sessionId = session.sessionId,
                    revokedAt = LocalDateTime.now(),
                ),
            )
        ) {
            RevokeSessionResult.Revoked -> Unit
            RevokeSessionResult.AlreadyRevoked -> Unit
            RevokeSessionResult.SessionNotFound -> Unit
        }
    }

    private fun validatePasswordComplexity(password: String) {
        val hasDigit = password.any { isAsciiDigit(it) }
        val hasLetter = password.any { isAsciiLetter(it) }
        val hasSpecial = password.any { !isAsciiDigit(it) && !isAsciiLetter(it) }

        if (listOf(hasDigit, hasLetter, hasSpecial).count { it } < 2) {
            throw BusinessException(
                ApiErrorCodes.PARAM_INVALID,
                "密码需包含数字、字母、特殊字符中的至少两类",
            )
        }
    }

    private fun isAsciiLetter(ch: Char): Boolean =
        ch in 'a'..'z' || ch in 'A'..'Z'

    private fun isAsciiDigit(ch: Char): Boolean =
        ch in '0'..'9'

    private fun validateUserStatus(user: UserAccountSnapshot) {
        if (user.status != UserStatus.ACTIVE.name) {
            throw BusinessException(ApiErrorCodes.STATUS_INVALID, "当前用户状态为 ${user.status}，不可登录")
        }
    }

    private fun UserAccountSnapshot.toJwtUser(): User = User(
        id = userId,
        username = username,
        nickname = nickname,
        email = email,
        avatarUrl = avatarUrl,
        profileBackgroundUrl = profileBackgroundUrl,
        role = role,
        status = status,
        level = 1,
    )
}
