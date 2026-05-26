package com.meow.gateway.internal.tx

import com.meow.gateway.internal.mapper.record.LikesMapper
import com.meow.gateway.internal.mapper.record.SavesMapper
import com.meow.gateway.internal.mapper.record.UserFollowsMapper
import com.meow.gateway.internal.mapper.record.UserTutorialProgressMapper
import com.meow.gateway.transaction.SetTutorialLikeCommand
import com.meow.gateway.transaction.SetTutorialSaveCommand
import com.meow.gateway.transaction.SetUserFollowCommand
import com.meow.gateway.transaction.ToggleRecordResult
import com.meow.gateway.transaction.UpsertTutorialProgressCommand
import com.meow.gateway.transaction.UpsertTutorialProgressResult
import com.meow.record.entity.Likes
import com.meow.record.entity.Saves
import com.meow.record.entity.UserFollows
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
    private val likesMapper: LikesMapper,
    private val savesMapper: SavesMapper,
    private val userFollowsMapper: UserFollowsMapper,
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

    fun setTutorialLike(command: SetTutorialLikeCommand): ToggleRecordResult = inTransaction {
        val existing = likesMapper.findByUserAndTutorial(command.userId, command.tutorialId)
        if (command.liked && existing == null) {
            likesMapper.insert(Likes(userId = command.userId, tutorialId = command.tutorialId))
        } else if (!command.liked && existing != null) {
            likesMapper.deleteByUserAndTutorial(command.userId, command.tutorialId)
        }
        ToggleRecordResult.Updated
    }

    fun setTutorialSave(command: SetTutorialSaveCommand): ToggleRecordResult = inTransaction {
        val existing = savesMapper.findByUserAndTutorial(command.userId, command.tutorialId)
        if (command.saved && existing == null) {
            savesMapper.insert(Saves(userId = command.userId, tutorialId = command.tutorialId))
        } else if (!command.saved && existing != null) {
            savesMapper.deleteByUserAndTutorial(command.userId, command.tutorialId)
        }
        ToggleRecordResult.Updated
    }

    fun setUserFollow(command: SetUserFollowCommand): ToggleRecordResult = inTransaction {
        val existing = userFollowsMapper.findByFollowerAndTarget(command.followerUserId, command.targetUserId)
        if (command.followed && existing == null) {
            userFollowsMapper.insert(UserFollows(followerUserId = command.followerUserId, targetUserId = command.targetUserId))
        } else if (!command.followed && existing != null) {
            userFollowsMapper.deleteByFollowerAndTarget(command.followerUserId, command.targetUserId)
        }
        ToggleRecordResult.Updated
    }

    private fun <T> inTransaction(block: () -> T): T = template.execute { block() }
        ?: throw IllegalStateException("record transaction returned null")
}
