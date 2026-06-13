package com.meow.gateway.internal.tx

import com.meow.auth.entity.Auth
import com.meow.auth.entity.Session
import com.meow.auth.entity.User
import com.meow.gateway.repository.IdentityRepository
import com.meow.gateway.transaction.CreateSessionCommand
import com.meow.gateway.transaction.CreateSessionResult
import com.meow.gateway.transaction.CreateUserWithAuthCommand
import com.meow.gateway.transaction.CreateUserWithAuthResult
import com.meow.gateway.transaction.RecordLoginFailureCommand
import com.meow.gateway.transaction.RecordLoginFailureResult
import com.meow.gateway.transaction.RecordLoginSuccessCommand
import com.meow.gateway.transaction.RecordLoginSuccessResult
import com.meow.gateway.transaction.RevokeSessionCommand
import com.meow.gateway.transaction.RevokeSessionResult
import com.meow.gateway.transaction.ResetUserPasswordCommand
import com.meow.gateway.transaction.ResetUserPasswordResult
import com.meow.gateway.transaction.MarkSessionUsedCommand
import com.meow.gateway.transaction.MarkSessionUsedResult
import com.meow.gateway.transaction.UpdateUserAvatarCommand
import com.meow.gateway.transaction.UpdateUserAvatarResult
import com.meow.gateway.transaction.UpdateUserProfileCommand
import com.meow.gateway.transaction.UpdateUserProfileResult
import com.meow.gateway.transaction.DisableUserCommand
import com.meow.gateway.transaction.DisableUserResult
import com.meow.gateway.transaction.BanUserCommand
import com.meow.gateway.transaction.BanUserResult
import com.meow.gateway.transaction.UnbanUserCommand
import com.meow.gateway.transaction.UnbanUserResult
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.stereotype.Component
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import java.time.LocalDateTime

@Component
class IdentityTxExecutor(
    @Qualifier("identityTransactionManager") transactionManager: PlatformTransactionManager,
    private val identityRepository: IdentityRepository,
) {
    private val template = TransactionTemplate(transactionManager)

    fun createUserWithAuth(command: CreateUserWithAuthCommand): CreateUserWithAuthResult = inTransaction {
        val now = LocalDateTime.now()
        val user = User(
            username = command.username,
            nickname = command.nickname,
            email = command.email,
            role = command.role,
            status = command.status,
            level = command.level,
            createdAt = now,
            updatedAt = now,
        )
        identityRepository.createUser(user)
        val userId = user.id ?: return@inTransaction CreateUserWithAuthResult.UserIdMissing
        identityRepository.createAuth(
            Auth(
                userId = userId,
                passwordHash = command.passwordHash,
                passwordUpdatedAt = now,
                loginFailCount = 0,
                createdAt = now,
                updatedAt = now,
            ),
        )
        CreateUserWithAuthResult.Created(userId)
    }

    fun recordLoginSuccess(command: RecordLoginSuccessCommand): RecordLoginSuccessResult = inTransaction {
        val auth = identityRepository.findAuthByUserId(command.userId) ?: return@inTransaction RecordLoginSuccessResult.AuthNotFound
        identityRepository.updateAuth(
            auth.copy(
                loginFailCount = 0,
                lockedUntil = null,
                lastLoginAt = command.loginAt,
                updatedAt = command.loginAt,
            ),
        )
        RecordLoginSuccessResult.Recorded
    }

    fun recordLoginFailure(command: RecordLoginFailureCommand): RecordLoginFailureResult = inTransaction {
        val auth = identityRepository.findAuthByUserId(command.userId) ?: return@inTransaction RecordLoginFailureResult.AuthNotFound
        val failCount = auth.loginFailCount + 1
        val lockedUntil = if (failCount >= command.maxLoginFailCount) command.failedAt.plusMinutes(command.lockMinutes) else auth.lockedUntil
        identityRepository.updateAuth(
            auth.copy(
                loginFailCount = failCount,
                lockedUntil = lockedUntil,
                updatedAt = command.failedAt,
            ),
        )
        RecordLoginFailureResult.Recorded(failCount = failCount, lockedUntil = lockedUntil)
    }

    fun createSession(command: CreateSessionCommand): CreateSessionResult = inTransaction {
        val now = LocalDateTime.now()
        val session = Session(
            userId = command.userId,
            refreshTokenHash = command.refreshTokenHash,
            jti = command.jti,
            revoked = false,
            expiresAt = command.expiresAt,
            createdAt = now,
            updatedAt = now,
        )
        identityRepository.createSession(session)
        val sessionId = session.id ?: return@inTransaction CreateSessionResult.SessionIdMissing
        CreateSessionResult.Created(sessionId)
    }

    fun markSessionUsed(command: MarkSessionUsedCommand): MarkSessionUsedResult = inTransaction {
        val session = identityRepository.findSessionById(command.sessionId) ?: return@inTransaction MarkSessionUsedResult.SessionNotFound
        identityRepository.updateSession(
            session.copy(
                lastUsedAt = command.usedAt,
                updatedAt = command.usedAt,
            ),
        )
        MarkSessionUsedResult.Updated
    }

    fun revokeSession(command: RevokeSessionCommand): RevokeSessionResult = inTransaction {
        val session = identityRepository.findSessionById(command.sessionId) ?: return@inTransaction RevokeSessionResult.SessionNotFound
        if (session.revoked) {
            return@inTransaction RevokeSessionResult.AlreadyRevoked
        }
        identityRepository.updateSession(
            session.copy(
                revoked = true,
                revokedAt = command.revokedAt,
                updatedAt = command.revokedAt,
            ),
        )
        RevokeSessionResult.Revoked
    }

    fun resetUserPassword(command: ResetUserPasswordCommand): ResetUserPasswordResult = inTransaction {
        val auth = identityRepository.findAuthByUserId(command.userId) ?: return@inTransaction ResetUserPasswordResult.AuthNotFound
        identityRepository.updateAuth(
            auth.copy(
                passwordHash = command.passwordHash,
                passwordUpdatedAt = command.updatedAt,
                loginFailCount = 0,
                lockedUntil = null,
                updatedAt = command.updatedAt,
            ),
        )
        if (command.revokeRefreshSessions) {
            identityRepository.revokeActiveSessionsByUserId(command.userId, command.updatedAt)
        }
        ResetUserPasswordResult.Updated
    }

    fun updateUserAvatar(command: UpdateUserAvatarCommand): UpdateUserAvatarResult = inTransaction {
        if (identityRepository.updateUserAvatar(command.userId, command.avatarUrl) == 0) {
            UpdateUserAvatarResult.UserNotFound
        } else {
            UpdateUserAvatarResult.Updated
        }
    }

    fun updateUserProfile(command: UpdateUserProfileCommand): UpdateUserProfileResult = inTransaction {
        val updated = identityRepository.updateUserProfile(
            command.userId,
            command.nickname,
            command.avatarUrl,
            command.hasProfileBackgroundUrl,
            command.profileBackgroundUrl,
        )
        if (updated == 0) UpdateUserProfileResult.UserNotFound else UpdateUserProfileResult.Updated
    }

    fun disableUser(command: DisableUserCommand): DisableUserResult = inTransaction {
        val updated = identityRepository.updateUserStatus(command.userId, "DISABLED")
        if (updated == 0) {
            DisableUserResult.UserNotFound
        } else {
            identityRepository.revokeActiveSessionsByUserId(command.userId, command.revokedAt)
            DisableUserResult.Disabled
        }
    }

    fun banUser(command: BanUserCommand): BanUserResult = inTransaction {
        val user = identityRepository.findUserById(command.userId)
            ?: return@inTransaction BanUserResult.UserNotFound
        if (user.role == "ADMIN") {
            return@inTransaction BanUserResult.TargetIsAdmin
        }
        if (user.status != "ACTIVE") {
            return@inTransaction BanUserResult.InvalidStatus
        }
        identityRepository.updateUserStatus(command.userId, "BANNED")
        identityRepository.revokeActiveSessionsByUserId(command.userId, command.revokedAt)
        BanUserResult.Banned(command.userId)
    }

    fun unbanUser(command: UnbanUserCommand): UnbanUserResult = inTransaction {
        val user = identityRepository.findUserById(command.userId)
            ?: return@inTransaction UnbanUserResult.UserNotFound
        if (user.status != "BANNED") {
            return@inTransaction UnbanUserResult.InvalidStatus
        }
        identityRepository.updateUserStatus(command.userId, "ACTIVE")
        UnbanUserResult.Unbanned(command.userId)
    }

    private fun <T> inTransaction(block: () -> T): T = template.execute { block() }
        ?: throw IllegalStateException("identity transaction returned null")
}
