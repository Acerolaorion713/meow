package com.meow.gateway.internal.tx

import com.meow.gateway.internal.mapper.record.LikesMapper
import com.meow.gateway.internal.mapper.record.SavesMapper
import com.meow.gateway.internal.mapper.record.UserNotesMapper
import com.meow.gateway.internal.mapper.record.UserFollowsMapper
import com.meow.gateway.internal.mapper.record.UserTutorialProgressMapper
import com.meow.gateway.internal.mapper.record.WatchHistoryMapper
import com.meow.gateway.transaction.BatchDeleteLearningProgressCommand
import com.meow.gateway.transaction.BatchDeleteLearningProgressResult
import com.meow.gateway.transaction.BatchDeleteWatchHistoryCommand
import com.meow.gateway.transaction.BatchDeleteWatchHistoryResult
import com.meow.gateway.transaction.ClearLearningProgressCommand
import com.meow.gateway.transaction.ClearLearningProgressResult
import com.meow.gateway.transaction.ClearProfileNotesCommand
import com.meow.gateway.transaction.ClearProfileNotesResult
import com.meow.gateway.transaction.ClearWatchHistoryCommand
import com.meow.gateway.transaction.ClearWatchHistoryResult
import com.meow.gateway.transaction.DeleteProfileNoteCommand
import com.meow.gateway.transaction.DeleteProfileNoteResult
import com.meow.gateway.transaction.DeleteLearningProgressCommand
import com.meow.gateway.transaction.DeleteLearningProgressResult
import com.meow.gateway.transaction.BatchDeleteProfileNotesCommand
import com.meow.gateway.transaction.BatchDeleteProfileNotesResult
import com.meow.gateway.transaction.SetTutorialLikeCommand
import com.meow.gateway.transaction.SetTutorialNoteCommand
import com.meow.gateway.transaction.SetTutorialNoteResult
import com.meow.gateway.transaction.SetTutorialSaveCommand
import com.meow.gateway.transaction.SetUserFollowCommand
import com.meow.gateway.transaction.ToggleRecordResult
import com.meow.gateway.transaction.UpsertTutorialProgressCommand
import com.meow.gateway.transaction.UpsertTutorialProgressResult
import com.meow.gateway.transaction.UpsertWatchHistoryCommand
import com.meow.gateway.transaction.UpsertWatchHistoryResult
import com.meow.gateway.transaction.DeleteWatchHistoryCommand
import com.meow.gateway.transaction.DeleteWatchHistoryResult
import com.meow.record.entity.Likes
import com.meow.record.entity.Saves
import com.meow.record.entity.UserFollows
import com.meow.record.entity.UserNote
import com.meow.record.entity.UserTutorialProgress
import com.meow.record.entity.WatchHistory
import java.time.OffsetDateTime
import org.springframework.dao.DuplicateKeyException
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.stereotype.Component
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate

@Component
class RecordTxExecutor(
    @Qualifier("recordTransactionManager") transactionManager: PlatformTransactionManager,
    private val progressMapper: UserTutorialProgressMapper,
    private val likesMapper: LikesMapper,
    private val savesMapper: SavesMapper,
    private val userNotesMapper: UserNotesMapper,
    private val userFollowsMapper: UserFollowsMapper,
    private val watchHistoryMapper: WatchHistoryMapper,
) {
    private val template = TransactionTemplate(transactionManager)

    fun upsertTutorialProgress(command: UpsertTutorialProgressCommand): UpsertTutorialProgressResult = inTransaction {
        val now = OffsetDateTime.now()
        val status = if (command.progressPercent >= 1.0) "COMPLETED" else "IN_PROGRESS"
        val completedAt = if (status == "COMPLETED") now else null
        val entity = UserTutorialProgress(
            userId = command.userId,
            tutorialId = command.tutorialId,
            lastPositionMs = command.lastPositionMs,
            progressPercent = command.progressPercent,
            currentStepIndex = command.currentStepIndex,
            firstViewedAt = now,
            lastViewedAt = now,
            completedAt = completedAt,
            status = status,
        )
        try {
            progressMapper.upsertByUserAndTutorial(entity)
        } catch (_: DuplicateKeyException) {
            // H2 can still race on MERGE under stress; the target row exists, so update it.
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

    fun setTutorialLike(command: SetTutorialLikeCommand): ToggleRecordResult = inTransaction {
        if (command.liked) {
            runIdempotentInsert {
                likesMapper.insert(Likes(userId = command.userId, tutorialId = command.tutorialId))
            }
        } else {
            likesMapper.deleteByUserAndTutorial(command.userId, command.tutorialId)
        }
        ToggleRecordResult.Updated
    }

    fun setTutorialSave(command: SetTutorialSaveCommand): ToggleRecordResult = inTransaction {
        if (command.saved) {
            runIdempotentInsert {
                savesMapper.insert(Saves(userId = command.userId, tutorialId = command.tutorialId))
            }
        } else {
            savesMapper.deleteByUserAndTutorial(command.userId, command.tutorialId)
        }
        ToggleRecordResult.Updated
    }

    fun setTutorialNote(command: SetTutorialNoteCommand): SetTutorialNoteResult = inTransaction {
        if (command.content.isBlank()) {
            userNotesMapper.deleteByUserAndTutorial(command.userId, command.tutorialId)
            SetTutorialNoteResult.Deleted(command.tutorialId)
        } else {
            val entity = UserNote(
                userId = command.userId,
                tutorialId = command.tutorialId,
                content = command.content,
                contentType = command.contentType,
            )
            try {
                userNotesMapper.upsertByUserAndTutorial(entity)
            } catch (_: DuplicateKeyException) {
                userNotesMapper.upsertByUserAndTutorial(entity)
            }
            val note = requireNotNull(userNotesMapper.findByUserAndTutorial(command.userId, command.tutorialId)) {
                "user note upsert succeeded but note was not found"
            }
            SetTutorialNoteResult.Updated(note)
        }
    }

    fun setUserFollow(command: SetUserFollowCommand): ToggleRecordResult = inTransaction {
        if (command.followed) {
            runIdempotentInsert {
                userFollowsMapper.insert(UserFollows(followerUserId = command.followerUserId, targetUserId = command.targetUserId))
            }
        } else {
            userFollowsMapper.deleteByFollowerAndTarget(command.followerUserId, command.targetUserId)
        }
        ToggleRecordResult.Updated
    }

    fun upsertWatchHistory(command: UpsertWatchHistoryCommand): UpsertWatchHistoryResult = inTransaction {
        val now = OffsetDateTime.now()
        val entity = WatchHistory(
            userId = command.userId,
            tutorialId = command.tutorialId,
            positionMs = command.positionMs,
            currentStepIndex = command.currentStepIndex,
            visitedAt = now,
        )
        try {
            watchHistoryMapper.upsertByUserAndTutorial(entity)
        } catch (_: DuplicateKeyException) {
            watchHistoryMapper.updateByUserAndTutorial(entity)
        }
        UpsertWatchHistoryResult.Updated(
            tutorialId = command.tutorialId,
            positionMs = command.positionMs,
            currentStepIndex = command.currentStepIndex,
            visitedAt = now,
        )
    }

    fun deleteLearningProgress(command: DeleteLearningProgressCommand): DeleteLearningProgressResult = inTransaction {
        val deleted = progressMapper.deleteByUserAndTutorial(command.userId, command.tutorialId)
        DeleteLearningProgressResult.Deleted(deleted.toLong())
    }

    fun batchDeleteLearningProgress(command: BatchDeleteLearningProgressCommand): BatchDeleteLearningProgressResult = inTransaction {
        val deleted = progressMapper.deleteByUserIdAndTutorialIds(command.userId, command.tutorialIds)
        BatchDeleteLearningProgressResult.Deleted(deleted.toLong())
    }

    fun clearLearningProgress(command: ClearLearningProgressCommand): ClearLearningProgressResult = inTransaction {
        val deleted = progressMapper.deleteByUserId(command.userId)
        ClearLearningProgressResult.Deleted(deleted.toLong())
    }

    fun deleteProfileNote(command: DeleteProfileNoteCommand): DeleteProfileNoteResult = inTransaction {
        val deleted = userNotesMapper.deleteByUserAndTutorial(command.userId, command.tutorialId)
        DeleteProfileNoteResult.Deleted(deleted.toLong())
    }

    fun batchDeleteProfileNotes(command: BatchDeleteProfileNotesCommand): BatchDeleteProfileNotesResult = inTransaction {
        val deleted = userNotesMapper.deleteByUserIdAndTutorialIds(command.userId, command.tutorialIds)
        BatchDeleteProfileNotesResult.Deleted(deleted.toLong())
    }

    fun clearProfileNotes(command: ClearProfileNotesCommand): ClearProfileNotesResult = inTransaction {
        val deleted = userNotesMapper.deleteByUserId(command.userId)
        ClearProfileNotesResult.Deleted(deleted.toLong())
    }

    fun deleteWatchHistory(command: DeleteWatchHistoryCommand): DeleteWatchHistoryResult = inTransaction {
        val deleted = watchHistoryMapper.deleteByUserAndTutorial(command.userId, command.tutorialId)
        DeleteWatchHistoryResult.Deleted(deleted.toLong())
    }

    fun batchDeleteWatchHistory(command: BatchDeleteWatchHistoryCommand): BatchDeleteWatchHistoryResult = inTransaction {
        val deleted = watchHistoryMapper.deleteByUserIdAndTutorialIds(command.userId, command.tutorialIds)
        BatchDeleteWatchHistoryResult.Deleted(deleted.toLong())
    }

    fun clearWatchHistory(command: ClearWatchHistoryCommand): ClearWatchHistoryResult = inTransaction {
        val deleted = watchHistoryMapper.deleteByUserId(command.userId)
        ClearWatchHistoryResult.Deleted(deleted.toLong())
    }

    private fun runIdempotentInsert(block: () -> Int) {
        try {
            block()
        } catch (_: DuplicateKeyException) {
            // A concurrent request already created the target row; the requested state is satisfied.
        }
    }

    private fun <T> inTransaction(block: () -> T): T = template.execute { block() }
        ?: throw IllegalStateException("record transaction returned null")
}
