package com.meow.gateway.transaction

import com.meow.auth.entity.Auth
import com.meow.auth.entity.Session
import com.meow.auth.entity.User

class CreateUserWithAuthCommand(
    val user: User,
    val auth: Auth,
)

sealed interface CreateUserWithAuthResult {
    data class Created(val userId: Long) : CreateUserWithAuthResult
    data object UserIdMissing : CreateUserWithAuthResult
}

class UpdateAuthCommand(val auth: Auth)

class AddSessionCommand(val session: Session)

class MarkSessionCommand(val session: Session)

fun DataTransaction.createUserWithAuth(command: CreateUserWithAuthCommand): CreateUserWithAuthResult =
    identityTxExecutor.inTransaction {
        identityRepository.createUser(command.user)
        val userId = command.user.id ?: return@inTransaction CreateUserWithAuthResult.UserIdMissing
        identityRepository.createAuth(command.auth.copy(userId = userId))
        CreateUserWithAuthResult.Created(userId)
    }

fun DataTransaction.updateAuth(command: UpdateAuthCommand) {
    identityTxExecutor.inTransaction {
        identityRepository.updateAuth(command.auth)
    }
}

fun DataTransaction.addSession(command: AddSessionCommand) {
    identityTxExecutor.inTransaction {
        identityRepository.createSession(command.session)
    }
}

fun DataTransaction.markSession(command: MarkSessionCommand) {
    identityTxExecutor.inTransaction {
        identityRepository.updateSession(command.session)
    }
}
