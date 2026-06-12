package com.meow.gateway.transaction

import java.time.OffsetDateTime
import com.meow.record.entity.UserNote

data class UpsertTutorialProgressCommand(
    val userId: Long,
    val tutorialId: Long,
    val lastPositionMs: Long,
    val progressPercent: Double,
    val currentStepIndex: Int?,
)

sealed interface UpsertTutorialProgressResult {
    data class Updated(
        val tutorialId: Long,
        val lastPositionMs: Long,
        val progressPercent: Double,
        val currentStepIndex: Int?,
        val updatedAt: OffsetDateTime,
    ) : UpsertTutorialProgressResult
}

data class UpsertWatchHistoryCommand(
    val userId: Long,
    val tutorialId: Long,
    val positionMs: Long,
    val currentStepIndex: Int?,
)

sealed interface UpsertWatchHistoryResult {
    data class Updated(
        val tutorialId: Long,
        val positionMs: Long,
        val currentStepIndex: Int?,
        val visitedAt: OffsetDateTime,
    ) : UpsertWatchHistoryResult
}

data class SetTutorialLikeCommand(val userId: Long, val tutorialId: Long, val liked: Boolean)
data class SetTutorialNoteCommand(
    val userId: Long,
    val tutorialId: Long,
    val content: String,
    val contentType: String,
)
data class SetTutorialSaveCommand(val userId: Long, val tutorialId: Long, val saved: Boolean)
data class SetUserFollowCommand(val followerUserId: Long, val targetUserId: Long, val followed: Boolean)

sealed interface ToggleRecordResult {
    data object Updated : ToggleRecordResult
}

sealed interface SetTutorialNoteResult {
    data class Updated(val note: UserNote) : SetTutorialNoteResult
    data class Deleted(val tutorialId: Long) : SetTutorialNoteResult
}

fun DataTransaction.upsertTutorialProgress(command: UpsertTutorialProgressCommand): UpsertTutorialProgressResult =
    recordTxExecutor.upsertTutorialProgress(command)

fun DataTransaction.upsertWatchHistory(command: UpsertWatchHistoryCommand): UpsertWatchHistoryResult =
    recordTxExecutor.upsertWatchHistory(command)

fun DataTransaction.setTutorialLike(command: SetTutorialLikeCommand): ToggleRecordResult =
    recordTxExecutor.setTutorialLike(command)

fun DataTransaction.setTutorialNote(command: SetTutorialNoteCommand): SetTutorialNoteResult =
    recordTxExecutor.setTutorialNote(command)

fun DataTransaction.setTutorialSave(command: SetTutorialSaveCommand): ToggleRecordResult =
    recordTxExecutor.setTutorialSave(command)

fun DataTransaction.setUserFollow(command: SetUserFollowCommand): ToggleRecordResult =
    recordTxExecutor.setUserFollow(command)
