package com.meow.gateway.transaction

import java.time.LocalDateTime

// --- Update Profile ---

data class UpdateUserProfileCommand(
    val userId: Long,
    val nickname: String,
    val avatarUrl: String?,
)

enum class UpdateUserProfileResult {
    Updated,
    UserNotFound,
}

// --- Disable User ---

data class DisableUserCommand(
    val userId: Long,
    val revokedAt: LocalDateTime,
)

sealed interface DisableUserResult {
    data object Disabled : DisableUserResult
    data object UserNotFound : DisableUserResult
}

// --- Delete Learning Progress ---

data class DeleteLearningProgressCommand(
    val userId: Long,
    val tutorialId: Long,
)

sealed interface DeleteLearningProgressResult {
    data class Deleted(val deletedCount: Long) : DeleteLearningProgressResult
}

data class BatchDeleteLearningProgressCommand(
    val userId: Long,
    val tutorialIds: List<Long>,
)

sealed interface BatchDeleteLearningProgressResult {
    data class Deleted(val deletedCount: Long) : BatchDeleteLearningProgressResult
}

data class ClearLearningProgressCommand(
    val userId: Long,
)

sealed interface ClearLearningProgressResult {
    data class Deleted(val deletedCount: Long) : ClearLearningProgressResult
}

// --- Delete Watch History ---

data class DeleteWatchHistoryCommand(
    val userId: Long,
    val tutorialId: Long,
)

sealed interface DeleteWatchHistoryResult {
    data class Deleted(val deletedCount: Long) : DeleteWatchHistoryResult
}

data class BatchDeleteWatchHistoryCommand(
    val userId: Long,
    val tutorialIds: List<Long>,
)

sealed interface BatchDeleteWatchHistoryResult {
    data class Deleted(val deletedCount: Long) : BatchDeleteWatchHistoryResult
}

data class ClearWatchHistoryCommand(
    val userId: Long,
)

sealed interface ClearWatchHistoryResult {
    data class Deleted(val deletedCount: Long) : ClearWatchHistoryResult
}

// --- Extension functions ---

fun DataTransaction.updateUserProfile(command: UpdateUserProfileCommand): UpdateUserProfileResult =
    identityTxExecutor.updateUserProfile(command)

fun DataTransaction.disableUser(command: DisableUserCommand): DisableUserResult =
    identityTxExecutor.disableUser(command)

fun DataTransaction.deleteLearningProgress(command: DeleteLearningProgressCommand): DeleteLearningProgressResult =
    recordTxExecutor.deleteLearningProgress(command)

fun DataTransaction.batchDeleteLearningProgress(command: BatchDeleteLearningProgressCommand): BatchDeleteLearningProgressResult =
    recordTxExecutor.batchDeleteLearningProgress(command)

fun DataTransaction.clearLearningProgress(command: ClearLearningProgressCommand): ClearLearningProgressResult =
    recordTxExecutor.clearLearningProgress(command)

fun DataTransaction.deleteWatchHistory(command: DeleteWatchHistoryCommand): DeleteWatchHistoryResult =
    recordTxExecutor.deleteWatchHistory(command)

fun DataTransaction.batchDeleteWatchHistory(command: BatchDeleteWatchHistoryCommand): BatchDeleteWatchHistoryResult =
    recordTxExecutor.batchDeleteWatchHistory(command)

fun DataTransaction.clearWatchHistory(command: ClearWatchHistoryCommand): ClearWatchHistoryResult =
    recordTxExecutor.clearWatchHistory(command)
