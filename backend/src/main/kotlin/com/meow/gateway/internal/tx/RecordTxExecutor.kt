package com.meow.gateway.internal.tx

import com.meow.gateway.internal.mapper.record.UserTutorialProgressMapper
import com.meow.gateway.transaction.UpsertTutorialProgressCommand
import com.meow.gateway.transaction.UpsertTutorialProgressResult
import com.meow.record.entity.UserTutorialProgress
import java.time.OffsetDateTime
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.stereotype.Component
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate

@Component
class RecordTxExecutor(
    @Qualifier("recordTransactionManager") transactionManager: PlatformTransactionManager,
    private val progressMapper: UserTutorialProgressMapper,
) {
    private val template = TransactionTemplate(transactionManager)

    fun upsertTutorialProgress(command: UpsertTutorialProgressCommand): UpsertTutorialProgressResult = inTransaction {
        val now = OffsetDateTime.now()
        val status = if (command.progressPercent >= 1.0) "COMPLETED" else "IN_PROGRESS"
        val completedAt = if (status == "COMPLETED") now else null
        val existing = progressMapper.findByUserAndTutorial(command.userId, command.tutorialId)
        val entity = UserTutorialProgress(
            id = existing?.id,
            userId = command.userId,
            tutorialId = command.tutorialId,
            lastPositionMs = command.lastPositionMs,
            progressPercent = command.progressPercent,
            currentStepIndex = command.currentStepIndex,
            firstViewedAt = existing?.firstViewedAt ?: now,
            lastViewedAt = now,
            completedAt = completedAt,
            status = status,
        )
        if (existing == null) {
            progressMapper.insert(entity)
        } else {
            progressMapper.updateByUserAndTutorial(entity)
        }
        UpsertTutorialProgressResult.Updated(
            tutorialId = command.tutorialId,
            lastPositionMs = command.lastPositionMs,
            progressPercent = command.progressPercent,
            currentStepIndex = command.currentStepIndex,
            updatedAt = now,
        )
    }

    private fun <T> inTransaction(block: () -> T): T = template.execute { block() }
        ?: throw IllegalStateException("record transaction returned null")
}
