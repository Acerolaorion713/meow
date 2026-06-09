package com.meow.gateway.transaction

import java.time.LocalDateTime
import java.util.UUID

class CreateUserWithAuthCommand(
    val username: String,
    val nickname: String,
    val email: String,
    val role: String,
    val status: String,
    val level: Int,
    val passwordHash: String,
)

sealed interface CreateUserWithAuthResult {
    data class Created(val userId: Long) : CreateUserWithAuthResult
    data object UserIdMissing : CreateUserWithAuthResult
}

class RecordLoginSuccessCommand(
    val userId: Long,
    val loginAt: LocalDateTime,
)

enum class RecordLoginSuccessResult {
    Recorded,
    AuthNotFound,
}

class RecordLoginFailureCommand(
    val userId: Long,
    val failedAt: LocalDateTime,
    val maxLoginFailCount: Int,
    val lockMinutes: Long,
)

sealed interface RecordLoginFailureResult {
    data class Recorded(val failCount: Int, val lockedUntil: LocalDateTime?) : RecordLoginFailureResult
    data object AuthNotFound : RecordLoginFailureResult
}

class CreateSessionCommand(
    val userId: Long,
    val refreshTokenHash: String,
    val jti: UUID,
    val expiresAt: LocalDateTime,
)

sealed interface CreateSessionResult {
    data class Created(val sessionId: Long) : CreateSessionResult
    data object SessionIdMissing : CreateSessionResult
}

class MarkSessionUsedCommand(
    val sessionId: Long,
    val usedAt: LocalDateTime,
)

enum class MarkSessionUsedResult {
    Updated,
    SessionNotFound,
}

class RevokeSessionCommand(
    val sessionId: Long,
    val revokedAt: LocalDateTime,
)

enum class RevokeSessionResult {
    Revoked,
    AlreadyRevoked,
    SessionNotFound,
}

data class ResetUserPasswordCommand(
    val userId: Long,
    val passwordHash: String,
    val updatedAt: LocalDateTime,
    val revokeRefreshSessions: Boolean = true,
)

sealed interface ResetUserPasswordResult {
    data object Updated : ResetUserPasswordResult
    data object AuthNotFound : ResetUserPasswordResult
}

data class UpdateUserAvatarCommand(
    val userId: Long,
    val avatarUrl: String,
)

enum class UpdateUserAvatarResult {
    Updated,
    UserNotFound,
}

data class BanUserCommand(
    val userId: Long,
    val revokedAt: LocalDateTime,
)

sealed interface BanUserResult {
    data class Banned(val userId: Long) : BanUserResult
    data object UserNotFound : BanUserResult
    data object TargetIsAdmin : BanUserResult
    data object InvalidStatus : BanUserResult
}

data class UnbanUserCommand(
    val userId: Long,
)

sealed interface UnbanUserResult {
    data class Unbanned(val userId: Long) : UnbanUserResult
    data object UserNotFound : UnbanUserResult
    data object InvalidStatus : UnbanUserResult
}

fun DataTransaction.createUserWithAuth(command: CreateUserWithAuthCommand): CreateUserWithAuthResult =
    identityTxExecutor.createUserWithAuth(command)

fun DataTransaction.recordLoginSuccess(command: RecordLoginSuccessCommand): RecordLoginSuccessResult =
    identityTxExecutor.recordLoginSuccess(command)

fun DataTransaction.recordLoginFailure(command: RecordLoginFailureCommand): RecordLoginFailureResult =
    identityTxExecutor.recordLoginFailure(command)

fun DataTransaction.createSession(command: CreateSessionCommand): CreateSessionResult =
    identityTxExecutor.createSession(command)

fun DataTransaction.markSessionUsed(command: MarkSessionUsedCommand): MarkSessionUsedResult =
    identityTxExecutor.markSessionUsed(command)

fun DataTransaction.revokeSession(command: RevokeSessionCommand): RevokeSessionResult =
    identityTxExecutor.revokeSession(command)

fun DataTransaction.resetUserPassword(command: ResetUserPasswordCommand): ResetUserPasswordResult =
    identityTxExecutor.resetUserPassword(command)

fun DataTransaction.updateUserAvatar(command: UpdateUserAvatarCommand): UpdateUserAvatarResult =
    identityTxExecutor.updateUserAvatar(command)

fun DataTransaction.banUser(command: BanUserCommand): BanUserResult =
    identityTxExecutor.banUser(command)

fun DataTransaction.unbanUser(command: UnbanUserCommand): UnbanUserResult =
    identityTxExecutor.unbanUser(command)
