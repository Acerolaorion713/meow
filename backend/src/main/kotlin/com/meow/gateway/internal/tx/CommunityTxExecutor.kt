package com.meow.gateway.internal.tx

import com.meow.content.entity.Communities
import com.meow.content.entity.CommunityMembers
import com.meow.gateway.internal.mapper.content.CommunitiesMapper
import com.meow.gateway.internal.mapper.content.CommunityMembersMapper
import com.meow.gateway.internal.mapper.identity.UserMapper
import com.meow.gateway.transaction.CreateCommunityCommand
import com.meow.gateway.transaction.CreateCommunityResult
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.stereotype.Component
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate

@Component
class CommunityTxExecutor(
    @Qualifier("contentTransactionManager") transactionManager: PlatformTransactionManager,
    private val communitiesMapper: CommunitiesMapper,
    private val communityMembersMapper: CommunityMembersMapper,
    private val userMapper: UserMapper,
) {
    private val template = TransactionTemplate(transactionManager)

    fun createCommunity(command: CreateCommunityCommand): CreateCommunityResult = inTransaction {
        if (communitiesMapper.countByName(command.name) > 0) {
            return@inTransaction CreateCommunityResult.NameAlreadyExists
        }
        if (communitiesMapper.countBySlug(command.slug) > 0) {
            return@inTransaction CreateCommunityResult.SlugAlreadyExists
        }
        val creator = userMapper.findById(command.createdByUserId)
            ?: return@inTransaction CreateCommunityResult.CreatorNotFound

        val community = Communities(
            name = command.name,
            slug = command.slug,
            description = command.description,
            coverUrl = null,
            status = "ACTIVE",
            createdBy = requireNotNull(creator.id),
        )
        communitiesMapper.insert(community)
        val communityId = community.id ?: return@inTransaction CreateCommunityResult.CommunityIdMissing

        communityMembersMapper.insert(
            CommunityMembers(
                communityId = communityId,
                userId = requireNotNull(creator.id),
                role = "OWNER",
                status = "ACTIVE",
            ),
        )
        CreateCommunityResult.Created(communityId)
    }

    private fun <T> inTransaction(block: () -> T): T = template.execute { block() }
        ?: throw IllegalStateException("content transaction returned null")
}
