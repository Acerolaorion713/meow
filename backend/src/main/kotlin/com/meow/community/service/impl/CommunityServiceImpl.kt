package com.meow.community.service.impl

import com.meow.common.exception.BusinessException
import com.meow.common.exception.ErrorCode
import com.meow.common.util.SecurityUtil
import com.meow.community.dto.request.CreateCommunityRequest
import com.meow.community.dto.response.CommunityCreatorSummaryResponse
import com.meow.community.dto.response.CommunityDetailResponse
import com.meow.community.dto.response.CommunityPageResponse
import com.meow.community.dto.response.CommunitySummaryResponse
import com.meow.community.dto.response.CreateCommunityResponse
import com.meow.community.service.CommunityService
import com.meow.gateway.DataGateway
import com.meow.gateway.query.CommunityDetail
import com.meow.gateway.query.CommunitySummary
import com.meow.gateway.query.FindCommunityStateQuery
import com.meow.gateway.query.FindCommunityDetailQuery
import com.meow.gateway.query.FindUserByIdQuery
import com.meow.gateway.query.ListCommunitiesQuery
import com.meow.gateway.query.PageResult
import com.meow.gateway.query.UserPublicProfileSummary
import com.meow.gateway.query.findCommunityState
import com.meow.gateway.query.findCommunityDetail
import com.meow.gateway.query.findUserById
import com.meow.gateway.query.listCommunities
import com.meow.gateway.transaction.AddCommunityFollowCommand
import com.meow.gateway.transaction.AddCommunityFollowResult
import com.meow.gateway.transaction.CreateCommunityCommand
import com.meow.gateway.transaction.CreateCommunityResult
import com.meow.gateway.transaction.RemoveCommunityFollowCommand
import com.meow.gateway.transaction.RemoveCommunityFollowResult
import com.meow.gateway.transaction.addCommunityFollow
import com.meow.gateway.transaction.createCommunity
import com.meow.gateway.transaction.removeCommunityFollow
import org.springframework.stereotype.Service

@Service
class CommunityServiceImpl(
    private val dataGateway: DataGateway,
) : CommunityService {
    override fun listCommunities(page: Int, size: Int): CommunityPageResponse =
        dataGateway.query.listCommunities(ListCommunitiesQuery(page = page, size = size)).toResponse()

    override fun getCommunityDetail(communityId: Long): CommunityDetailResponse {
        val detail = dataGateway.query.findCommunityDetail(FindCommunityDetailQuery(communityId))
            ?: throw BusinessException(ErrorCode.COMMUNITY_NOT_FOUND)
        return detail.toResponse()
    }

    override fun createCommunity(request: CreateCommunityRequest): CreateCommunityResponse {
        val userId = SecurityUtil.getCurrentUserId()
        if (dataGateway.query.findUserById(FindUserByIdQuery(userId)) == null) {
            throw BusinessException(ErrorCode.USER_NOT_FOUND)
        }
        return when (
            val result = dataGateway.transaction.createCommunity(
                CreateCommunityCommand(
                    name = request.name.trim(),
                    slug = request.slug.trim(),
                    description = request.description?.trim()?.takeIf { it.isNotEmpty() },
                    createdByUserId = userId,
                ),
            )
        ) {
            is CreateCommunityResult.Created -> CreateCommunityResponse(result.communityId)
            CreateCommunityResult.NameAlreadyExists -> throw BusinessException(ErrorCode.COMMUNITY_NAME_ALREADY_EXISTS)
            CreateCommunityResult.SlugAlreadyExists -> throw BusinessException(ErrorCode.COMMUNITY_SLUG_ALREADY_EXISTS)
            CreateCommunityResult.CommunityIdMissing -> throw BusinessException(ErrorCode.INTERNAL_SERVER_ERROR, "创建社区失败")
        }
    }

    override fun followCommunity(communityId: Long) {
        val userId = SecurityUtil.getCurrentUserId()
        val community = dataGateway.query.findCommunityState(FindCommunityStateQuery(communityId))
            ?: throw BusinessException(ErrorCode.COMMUNITY_NOT_FOUND)
        if (community.status != "ACTIVE") {
            throw BusinessException(ErrorCode.COMMUNITY_STATUS_INVALID)
        }
        when (dataGateway.transaction.addCommunityFollow(AddCommunityFollowCommand(userId = userId, communityId = communityId))) {
            AddCommunityFollowResult.Succeeded,
            AddCommunityFollowResult.AlreadyFollowed,
            -> Unit
        }
    }

    override fun unfollowCommunity(communityId: Long) {
        val userId = SecurityUtil.getCurrentUserId()
        dataGateway.query.findCommunityState(FindCommunityStateQuery(communityId))
            ?: throw BusinessException(ErrorCode.COMMUNITY_NOT_FOUND)
        when (dataGateway.transaction.removeCommunityFollow(RemoveCommunityFollowCommand(userId = userId, communityId = communityId))) {
            RemoveCommunityFollowResult.Succeeded,
            RemoveCommunityFollowResult.NotFollowing,
            -> Unit
        }
    }

    private fun PageResult<CommunitySummary>.toResponse(): CommunityPageResponse = CommunityPageResponse(
        page = page,
        size = size,
        total = total,
        items = items.map { it.toResponse() },
    )

    private fun CommunitySummary.toResponse(): CommunitySummaryResponse = CommunitySummaryResponse(
        communityId = communityId,
        name = name,
        slug = slug,
        description = description,
        coverUrl = coverUrl,
        status = status,
        createdBy = createdBy,
        creator = creator?.toResponse(),
        followerCount = followerCount,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

    private fun CommunityDetail.toResponse(): CommunityDetailResponse = CommunityDetailResponse(
        communityId = communityId,
        name = name,
        slug = slug,
        description = description,
        coverUrl = coverUrl,
        status = status,
        createdBy = createdBy,
        creator = creator?.toResponse(),
        followerCount = followerCount,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

    private fun UserPublicProfileSummary.toResponse(): CommunityCreatorSummaryResponse = CommunityCreatorSummaryResponse(
        userId = userId,
        username = username,
        nickname = nickname,
        avatarUrl = avatarUrl,
    )
}
