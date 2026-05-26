package com.meow.gateway.transaction

import java.time.OffsetDateTime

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

data class SetTutorialLikeCommand(val userId: Long, val tutorialId: Long, val liked: Boolean)
data class SetTutorialSaveCommand(val userId: Long, val tutorialId: Long, val saved: Boolean)
data class SetUserFollowCommand(val followerUserId: Long, val targetUserId: Long, val followed: Boolean)

sealed interface ToggleRecordResult {
    data object Updated : ToggleRecordResult
}

fun DataTransaction.upsertTutorialProgress(command: UpsertTutorialProgressCommand): UpsertTutorialProgressResult =
    recordTxExecutor.upsertTutorialProgress(command)

fun DataTransaction.setTutorialLike(command: SetTutorialLikeCommand): ToggleRecordResult =
    recordTxExecutor.setTutorialLike(command)

fun DataTransaction.setTutorialSave(command: SetTutorialSaveCommand): ToggleRecordResult =
    recordTxExecutor.setTutorialSave(command)

fun DataTransaction.setUserFollow(command: SetUserFollowCommand): ToggleRecordResult =
    recordTxExecutor.setUserFollow(command)
