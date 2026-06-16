package com.meow.gateway.internal.tx

import com.meow.record.entity.CommunityFollows
import com.meow.gateway.internal.mapper.record.CommunityFollowsMapper
import com.meow.gateway.transaction.AddCommunityFollowCommand
import com.meow.gateway.transaction.AddCommunityFollowResult
import com.meow.gateway.transaction.RemoveCommunityFollowCommand
import com.meow.gateway.transaction.RemoveCommunityFollowResult
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.dao.DuplicateKeyException
import org.springframework.stereotype.Component
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate

@Component
class CommunityFollowTxExecutor(
    @Qualifier("recordTransactionManager") transactionManager: PlatformTransactionManager,
    private val communityFollowsMapper: CommunityFollowsMapper,
) {
    private val template = TransactionTemplate(transactionManager)

    fun addCommunityFollow(command: AddCommunityFollowCommand): AddCommunityFollowResult = inTransaction {
        if (communityFollowsMapper.existsByUserIdAndCommunityId(command.userId, command.communityId)) {
            return@inTransaction AddCommunityFollowResult.AlreadyFollowed
        }
        try {
            communityFollowsMapper.insert(CommunityFollows(userId = command.userId, communityId = command.communityId))
        } catch (_: DuplicateKeyException) {
            return@inTransaction AddCommunityFollowResult.AlreadyFollowed
        }
        AddCommunityFollowResult.Succeeded
    }

    fun removeCommunityFollow(command: RemoveCommunityFollowCommand): RemoveCommunityFollowResult = inTransaction {
        val deleted = communityFollowsMapper.deleteByUserIdAndCommunityId(command.userId, command.communityId)
        if (deleted == 0) RemoveCommunityFollowResult.NotFollowing else RemoveCommunityFollowResult.Succeeded
    }

    private fun <T> inTransaction(block: () -> T): T = template.execute { block() }
        ?: throw IllegalStateException("record transaction returned null")
}
