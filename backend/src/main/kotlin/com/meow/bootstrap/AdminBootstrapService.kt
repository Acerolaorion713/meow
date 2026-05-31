package com.meow.bootstrap

import com.meow.auth.enums.UserRole
import com.meow.auth.enums.UserStatus
import com.meow.common.util.PasswordUtil
import com.meow.gateway.DataGateway
import com.meow.gateway.query.FindLoginCredentialByUserIdQuery
import com.meow.gateway.query.FindUserByEmailQuery
import com.meow.gateway.query.FindUserByUsernameQuery
import com.meow.gateway.query.UserAccountSnapshot
import com.meow.gateway.query.findLoginCredentialByUserId
import com.meow.gateway.query.findUserByEmail
import com.meow.gateway.query.findUserByUsername
import com.meow.gateway.transaction.CreateUserWithAuthCommand
import com.meow.gateway.transaction.CreateUserWithAuthResult
import com.meow.gateway.transaction.ResetUserPasswordCommand
import com.meow.gateway.transaction.ResetUserPasswordResult
import com.meow.gateway.transaction.createUserWithAuth
import com.meow.gateway.transaction.resetUserPassword
import org.springframework.stereotype.Service
import java.time.LocalDateTime

@Service
class AdminBootstrapService(
    private val properties: AdminBootstrapProperties,
    private val dataGateway: DataGateway,
    private val passwordUtil: PasswordUtil,
) {
    fun ensureAdminUser(): AdminBootstrapResult {
        if (!properties.enabled) {
            return AdminBootstrapResult.Disabled
        }
        validateProperties()

        val userByUsername = dataGateway.query.findUserByUsername(FindUserByUsernameQuery(properties.username))
        val userByEmail = dataGateway.query.findUserByEmail(FindUserByEmailQuery(properties.email))

        if (userByUsername != null) {
            validateExistingAdmin(userByUsername, userByEmail)
            return syncExistingAdminPassword(userByUsername)
        }
        if (userByEmail != null) {
            throw IllegalStateException("Admin bootstrap email already belongs to another user")
        }

        return when (
            val result = dataGateway.transaction.createUserWithAuth(
                CreateUserWithAuthCommand(
                    username = properties.username,
                    nickname = properties.nickname,
                    email = properties.email,
                    role = UserRole.ADMIN.name,
                    status = UserStatus.ACTIVE.name,
                    level = 1,
                    passwordHash = passwordUtil.encode(properties.password),
                ),
            )
        ) {
            is CreateUserWithAuthResult.Created -> AdminBootstrapResult.Created(properties.username)
            CreateUserWithAuthResult.UserIdMissing -> throw IllegalStateException("Admin bootstrap failed to create user")
        }
    }

    private fun syncExistingAdminPassword(user: UserAccountSnapshot): AdminBootstrapResult {
        val credential = dataGateway.query.findLoginCredentialByUserId(FindLoginCredentialByUserIdQuery(user.userId))
            ?: throw IllegalStateException("Admin bootstrap auth not found")
        if (passwordUtil.matches(properties.password, credential.passwordHash)) {
            return AdminBootstrapResult.AlreadyExists(properties.username)
        }

        return when (
            dataGateway.transaction.resetUserPassword(
                ResetUserPasswordCommand(
                    userId = user.userId,
                    passwordHash = passwordUtil.encode(properties.password),
                    updatedAt = LocalDateTime.now(),
                ),
            )
        ) {
            ResetUserPasswordResult.Updated -> AdminBootstrapResult.PasswordReset(properties.username)
            ResetUserPasswordResult.AuthNotFound -> throw IllegalStateException("Admin bootstrap auth not found")
        }
    }

    private fun validateExistingAdmin(userByUsername: UserAccountSnapshot, userByEmail: UserAccountSnapshot?) {
        if (userByUsername.email != properties.email) {
            throw IllegalStateException("Admin bootstrap username already exists with a different email")
        }
        if (userByEmail != null && userByEmail.userId != userByUsername.userId) {
            throw IllegalStateException("Admin bootstrap email already belongs to another user")
        }
        if (userByUsername.role != UserRole.ADMIN.name) {
            throw IllegalStateException("Admin bootstrap username already exists but is not ADMIN")
        }
        if (userByUsername.status != UserStatus.ACTIVE.name) {
            throw IllegalStateException("Admin bootstrap username already exists but is not ACTIVE")
        }
    }

    private fun validateProperties() {
        requireLength("username", properties.username, 4, 50)
        requireLength("nickname", properties.nickname, 2, 50)
        requireLength("email", properties.email, 1, 100)
        if (!EMAIL_PATTERN.matches(properties.email)) {
            throw IllegalStateException("Admin bootstrap email is invalid")
        }
        requireLength("password", properties.password, 6, 20)
    }

    private fun requireLength(name: String, value: String, min: Int, max: Int) {
        if (value.isBlank() || value.length < min || value.length > max) {
            throw IllegalStateException("Admin bootstrap $name length must be between $min and $max")
        }
    }

    companion object {
        private val EMAIL_PATTERN = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
    }
}

sealed interface AdminBootstrapResult {
    data object Disabled : AdminBootstrapResult
    data class Created(val username: String) : AdminBootstrapResult
    data class AlreadyExists(val username: String) : AdminBootstrapResult
    data class PasswordReset(val username: String) : AdminBootstrapResult
}
