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

fun DataTransaction.upsertTutorialProgress(command: UpsertTutorialProgressCommand): UpsertTutorialProgressResult =
    recordTxExecutor.upsertTutorialProgress(command)
