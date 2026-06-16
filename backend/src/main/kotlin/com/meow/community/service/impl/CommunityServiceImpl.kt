package com.meow.community.service.impl

import com.meow.common.exception.ApiErrorCodes
import com.meow.common.exception.BusinessException
import com.meow.common.util.SecurityUtil
import com.meow.community.dto.request.CreateCommunityRequest
import com.meow.community.dto.response.CommunityDetailDto
import com.meow.community.dto.response.CommunityFollowStateDto
import com.meow.community.dto.response.CommunityOverviewDto
import com.meow.community.dto.response.CommunityPageResponse
import com.meow.community.dto.response.CommunitySummaryDto
import com.meow.community.dto.response.CommunityTutorialCommunityDto
import com.meow.community.dto.response.CommunityTutorialDto
import com.meow.community.service.CommunityService
import com.meow.gateway.DataGateway
import com.meow.gateway.query.CommunityDetail
import com.meow.gateway.query.CommunityListView
import com.meow.gateway.query.CommunityOverview
import com.meow.gateway.query.CommunitySummary
import com.meow.gateway.query.CommunityTutorial
import com.meow.gateway.query.CountTutorialEngagementQuery
import com.meow.gateway.query.FindCommunityDetailQuery
import com.meow.gateway.query.FindCommunityOverviewQuery
import com.meow.gateway.query.FindCommunityStateQuery
import com.meow.gateway.query.FindResourcesByUrlsQuery
import com.meow.gateway.query.FindUserByIdQuery
import com.meow.gateway.query.FindUsersByIdsQuery
import com.meow.gateway.query.FindViewerTutorialStateQuery
import com.meow.gateway.query.ListCommunitiesQuery
import com.meow.gateway.query.ListCommunityTutorialsQuery
import com.meow.gateway.query.PageResult
import com.meow.gateway.query.UserAccountSnapshot
import com.meow.gateway.query.countTutorialEngagement
import com.meow.gateway.query.findCommunityDetail
import com.meow.gateway.query.findCommunityOverview
import com.meow.gateway.query.findCommunityState
import com.meow.gateway.query.findResourcesByUrls
import com.meow.gateway.query.findUserById
import com.meow.gateway.query.findUsersByIds
import com.meow.gateway.query.findViewerTutorialState
import com.meow.gateway.query.listCommunities
import com.meow.gateway.query.listCommunityTutorials
import com.meow.gateway.transaction.AddCommunityFollowCommand
import com.meow.gateway.transaction.CreateCommunityCommand
import com.meow.gateway.transaction.CreateCommunityResult
import com.meow.gateway.transaction.RemoveCommunityFollowCommand
import com.meow.gateway.transaction.addCommunityFollow
import com.meow.gateway.transaction.createCommunity
import com.meow.gateway.transaction.removeCommunityFollow
import com.meow.tutorial.dto.HomeAuthorDto
import com.meow.tutorial.dto.HomeViewerStateDto
import com.meow.tutorial.dto.PageResponse
import com.meow.tutorial.dto.ResourceRefDto
import com.meow.tutorial.dto.TutorialStatsDto
import org.springframework.stereotype.Service

@Service
class CommunityServiceImpl(
    private val dataGateway: DataGateway,
) : CommunityService {
    override fun getOverview(): CommunityOverviewDto =
        dataGateway.query.findCommunityOverview(FindCommunityOverviewQuery(SecurityUtil.getCurrentUserIdOrNull())).toResponse()

    override fun listCommunities(view: String?, page: Int, size: Int): CommunityPageResponse {
        val listView = parseView(view)
        val viewerUserId = SecurityUtil.getCurrentUserIdOrNull()
        if (listView == CommunityListView.FOLLOWED && viewerUserId == null) {
            throw BusinessException(ApiErrorCodes.ACCESS_TOKEN_MISSING, "access token missing")
        }
        return dataGateway.query.listCommunities(
            ListCommunitiesQuery(view = listView, page = page, size = size, viewerUserId = viewerUserId),
        ).toResponse()
    }

    override fun getCommunityDetail(communityIdOrSlug: String): CommunityDetailDto {
        val detail = dataGateway.query.findCommunityDetail(
            FindCommunityDetailQuery(communityIdOrSlug, SecurityUtil.getCurrentUserIdOrNull()),
        ) ?: throw BusinessException(ApiErrorCodes.NOT_FOUND, "community not found")
        return detail.toResponse()
    }

    override fun listCommunityTutorials(communityIdOrSlug: String, page: Int, size: Int): PageResponse<CommunityTutorialDto> {
        val viewerUserId = SecurityUtil.getCurrentUserIdOrNull()
        val result = dataGateway.query.listCommunityTutorials(
            ListCommunityTutorialsQuery(communityIdOrSlug, page, size, viewerUserId),
        ) ?: throw BusinessException(ApiErrorCodes.NOT_FOUND, "community not found")
        return result.toTutorialResponse(viewerUserId)
    }

    override fun createCommunity(request: CreateCommunityRequest): CommunityDetailDto {
        val loginUser = SecurityUtil.getCurrentLoginUser()
        val user = dataGateway.query.findUserById(FindUserByIdQuery(loginUser.userId))
            ?: throw BusinessException(ApiErrorCodes.NOT_FOUND, "user not found")
        if (user.role != "CREATOR" && user.role != "ADMIN") {
            throw BusinessException(ApiErrorCodes.FORBIDDEN, "forbidden")
        }

        val normalized = request.normalized()
        val result = dataGateway.transaction.createCommunity(
            CreateCommunityCommand(
                name = normalized.name,
                slug = normalized.slug,
                description = normalized.description,
                createdByUserId = loginUser.userId,
            ),
        )
        val communityId = when (result) {
            is CreateCommunityResult.Created -> result.communityId
            CreateCommunityResult.NameAlreadyExists -> throw BusinessException(ApiErrorCodes.COMMUNITY_NAME_EXISTS, "community name exists")
            CreateCommunityResult.SlugAlreadyExists -> throw BusinessException(ApiErrorCodes.COMMUNITY_SLUG_EXISTS, "community slug exists")
            CreateCommunityResult.CommunityIdMissing -> throw BusinessException(ApiErrorCodes.INTERNAL_SERVER_ERROR, "create community failed")
        }
        dataGateway.transaction.addCommunityFollow(AddCommunityFollowCommand(loginUser.userId, communityId))
        return getCommunityDetail(communityId.toString())
    }

    override fun followCommunity(communityIdOrSlug: String): CommunityFollowStateDto {
        val userId = SecurityUtil.getCurrentUserId()
        val community = dataGateway.query.findCommunityState(FindCommunityStateQuery(communityIdOrSlug))
            ?: throw BusinessException(ApiErrorCodes.NOT_FOUND, "community not found")
        dataGateway.transaction.addCommunityFollow(AddCommunityFollowCommand(userId, community.communityId))
        return CommunityFollowStateDto(
            communityId = community.communityId,
            followed = true,
            followerCount = currentFollowerCount(community.communityId),
        )
    }

    override fun unfollowCommunity(communityIdOrSlug: String): CommunityFollowStateDto {
        val userId = SecurityUtil.getCurrentUserId()
        val community = dataGateway.query.findCommunityState(FindCommunityStateQuery(communityIdOrSlug))
            ?: throw BusinessException(ApiErrorCodes.NOT_FOUND, "community not found")
        dataGateway.transaction.removeCommunityFollow(RemoveCommunityFollowCommand(userId, community.communityId))
        return CommunityFollowStateDto(
            communityId = community.communityId,
            followed = false,
            followerCount = currentFollowerCount(community.communityId),
        )
    }

    private fun currentFollowerCount(communityId: Long): Long =
        dataGateway.query.findCommunityDetail(FindCommunityDetailQuery(communityId.toString(), null))?.followerCount ?: 0

    private fun parseView(view: String?): CommunityListView =
        try {
            CommunityListView.valueOf(view?.uppercase()?.takeIf { it.isNotBlank() } ?: "ALL")
        } catch (_: IllegalArgumentException) {
            throw BusinessException(ApiErrorCodes.PARAM_INVALID, "view invalid")
        }

    private fun CreateCommunityRequest.normalized(): NormalizedCreateCommunityRequest {
        val normalizedName = name.trim()
        val normalizedSlug = slug.trim()
        val normalizedDescription = description?.trim()?.takeIf { it.isNotEmpty() }
        if (normalizedName.isEmpty() || normalizedName.length > 100) {
            throw BusinessException(ApiErrorCodes.PARAM_INVALID, "name invalid")
        }
        if (normalizedSlug.isEmpty() ||
            normalizedSlug.length > 100 ||
            !SLUG_REGEX.matches(normalizedSlug) ||
            normalizedSlug.none { it in 'a'..'z' }
        ) {
            throw BusinessException(ApiErrorCodes.PARAM_INVALID, "Slug 只能包含小写字母、数字和短横线，且不能以短横线开头或结尾")
        }
        if (normalizedSlug in RESERVED_SLUGS) {
            throw BusinessException(ApiErrorCodes.PARAM_INVALID, "该 Slug 为系统保留字段，请更换")
        }
        if ((normalizedDescription?.length ?: 0) > 500) {
            throw BusinessException(ApiErrorCodes.PARAM_INVALID, "description invalid")
        }
        return NormalizedCreateCommunityRequest(normalizedName, normalizedSlug, normalizedDescription)
    }

    private fun CommunityOverview.toResponse(): CommunityOverviewDto =
        CommunityOverviewDto(communityCount, tutorialCount, followCount)

    private fun PageResult<CommunitySummary>.toResponse(): CommunityPageResponse = CommunityPageResponse(
        items = items.map { it.toResponse() },
        page = page,
        size = size,
        total = total,
        hasNext = page.toLong() * size < total,
    )

    private fun CommunitySummary.toResponse(): CommunitySummaryDto = CommunitySummaryDto(
        id = id,
        slug = slug,
        name = name,
        description = description,
        coverUrl = coverUrl,
        status = status,
        followerCount = followerCount,
        tutorialCount = tutorialCount,
        followed = followed,
        createdAt = createdAt,
        updatedAt = updatedAt,
        latestTutorialPublishedAt = latestTutorialPublishedAt,
    )

    private fun CommunityDetail.toResponse(): CommunityDetailDto = CommunityDetailDto(
        id = id,
        slug = slug,
        name = name,
        description = description,
        coverUrl = coverUrl,
        status = status,
        followerCount = followerCount,
        tutorialCount = tutorialCount,
        followed = followed,
        createdAt = createdAt,
        updatedAt = updatedAt,
        latestTutorialPublishedAt = latestTutorialPublishedAt,
    )

    private fun PageResult<CommunityTutorial>.toTutorialResponse(viewerUserId: Long?): PageResponse<CommunityTutorialDto> {
        val tutorialIds = items.map { it.id }.toSet()
        val authorIds = items.map { it.authorUserId }.toSet()
        val users = dataGateway.query.findUsersByIds(FindUsersByIdsQuery(authorIds))
        val urls = items.flatMap { listOfNotNull(it.coverUrl, users[it.authorUserId]?.avatarUrl) }.toSet()
        val resources = dataGateway.query.findResourcesByUrls(FindResourcesByUrlsQuery(urls))
        val engagement = dataGateway.query.countTutorialEngagement(CountTutorialEngagementQuery(tutorialIds))
        val viewer = viewerUserId?.let { dataGateway.query.findViewerTutorialState(FindViewerTutorialStateQuery(it, tutorialIds)) }
        val dtoItems = items.map { item ->
            val author = users[item.authorUserId]
            CommunityTutorialDto(
                id = item.id,
                title = item.title,
                summary = item.summary,
                cover = item.coverUrl?.let { ResourceRefDto(resources[it]?.id, it) },
                durationMs = item.durationMs,
                publishedAt = item.publishedAt?.toString(),
                author = author.toHomeAuthor(item.authorUserId, resources),
                stats = TutorialStatsDto(
                    viewCount = 0,
                    likeCount = engagement.likeCounts[item.id] ?: 0,
                    commentCount = engagement.commentCounts[item.id] ?: 0,
                    saveCount = engagement.saveCounts[item.id] ?: 0,
                ),
                viewerState = viewer?.let {
                    HomeViewerStateDto(
                        liked = it.likedTutorialIds.contains(item.id),
                        saved = it.savedTutorialIds.contains(item.id),
                    )
                },
                community = CommunityTutorialCommunityDto(item.communityId, item.communitySlug, item.communityName),
            )
        }
        return PageResponse(dtoItems, page, size, total, page.toLong() * size < total)
    }

    private fun UserAccountSnapshot?.toHomeAuthor(
        fallbackUserId: Long,
        resources: Map<String, com.meow.gateway.query.ResourceSnapshot>,
    ): HomeAuthorDto = HomeAuthorDto(
        id = this?.userId ?: fallbackUserId,
        nickname = this?.nickname ?: "Unknown",
        avatar = this?.avatarUrl?.let { ResourceRefDto(resources[it]?.id, it) },
    )

    private data class NormalizedCreateCommunityRequest(
        val name: String,
        val slug: String,
        val description: String?,
    )

    private companion object {
        private val SLUG_REGEX = Regex("^[a-z0-9]+(?:-[a-z0-9]+)*$")
        private val RESERVED_SLUGS = setOf("overview", "search", "me")
    }
}
