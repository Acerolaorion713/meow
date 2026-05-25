package com.meow.tutorial.service

import com.meow.common.exception.BusinessException
import com.meow.common.exception.ApiErrorCodes
import com.meow.common.util.SecurityUtil
import com.meow.gateway.DataGateway
import com.meow.gateway.query.CountTutorialEngagementQuery
import com.meow.gateway.query.CountUserFollowersQuery
import com.meow.gateway.query.FindResourceByUrlQuery
import com.meow.gateway.query.FindResourcesByUrlsQuery
import com.meow.gateway.query.FindMediaWorkspaceQuery
import com.meow.gateway.query.FindPlayableHomeTutorialsByIdsQuery
import com.meow.gateway.query.FindTutorialAccessQuery
import com.meow.gateway.query.FindTutorialProgressQuery
import com.meow.gateway.query.FindUserByIdQuery
import com.meow.gateway.query.FindViewerFollowStateQuery
import com.meow.gateway.query.FindViewerTutorialStateQuery
import com.meow.gateway.query.ListHomeTutorialsQuery
import com.meow.gateway.query.ListRecentProgressQuery
import com.meow.gateway.query.findMediaWorkspace
import com.meow.gateway.query.countTutorialEngagement
import com.meow.gateway.query.countUserFollowers
import com.meow.gateway.query.findResourceByUrl
import com.meow.gateway.query.findResourcesByUrls
import com.meow.gateway.query.findPlayableHomeTutorialsByIds
import com.meow.gateway.query.findTutorialAccess
import com.meow.gateway.query.findTutorialProgress
import com.meow.gateway.query.findUserById
import com.meow.gateway.query.findViewerFollowState
import com.meow.gateway.query.findViewerTutorialState
import com.meow.gateway.query.listHomeTutorials
import com.meow.gateway.query.listRecentProgress
import com.meow.gateway.transaction.ApproveTutorialReviewCommand
import com.meow.gateway.transaction.ApproveTutorialReviewResult
import com.meow.gateway.transaction.UpsertTutorialProgressCommand
import com.meow.gateway.transaction.UpsertTutorialProgressResult
import com.meow.gateway.transaction.approveTutorialReview
import com.meow.gateway.transaction.upsertTutorialProgress
import com.meow.media.client.exception.MediaClientException
import com.meow.media.orchestration.MediaOrchestrationService
import com.meow.tutorial.dto.ReviewApproveResponse
import com.meow.tutorial.dto.ContinueLearningDto
import com.meow.tutorial.dto.HomeAuthorDto
import com.meow.tutorial.dto.HomeTutorialDto
import com.meow.tutorial.dto.HomeViewerStateDto
import com.meow.tutorial.dto.PageResponse
import com.meow.tutorial.dto.ProgressPatchRequest
import com.meow.tutorial.dto.ProgressResponse
import com.meow.tutorial.dto.ResourceRefDto
import com.meow.tutorial.dto.TutorialStatsDto
import com.meow.tutorial.dto.WorkspaceAuthorDto
import com.meow.tutorial.dto.WorkspaceSourceDto
import com.meow.tutorial.dto.TutorialWorkspaceResponse
import com.meow.tutorial.dto.WorkspaceTrackDto
import com.meow.tutorial.dto.WorkspaceTutorialDto
import com.meow.tutorial.dto.WorkspaceVideoDto
import com.meow.tutorial.dto.WorkspaceViewerStateDto
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Service

@Service
class TutorialMediaService(
    private val dataGateway: DataGateway,
    private val mediaOrchestrationService: MediaOrchestrationService,
) {
    fun approveReview(tutorialId: Long): ReviewApproveResponse {
        val loginUser = SecurityUtil.getCurrentLoginUser()
        if (loginUser.authorities.none { it.authority == "ROLE_ADMIN" }) {
            throw BusinessException(ApiErrorCodes.FORBIDDEN, "admin role is required")
        }
        val approved = when (val result = dataGateway.transaction.approveTutorialReview(
            ApproveTutorialReviewCommand(tutorialId, loginUser.userId)
        )) {
            is ApproveTutorialReviewResult.Approved -> result
            ApproveTutorialReviewResult.TutorialNotFound,
            ApproveTutorialReviewResult.PrimaryVideoNotFound -> throw BusinessException(ApiErrorCodes.NOT_FOUND, "tutorial primary video not found")
            ApproveTutorialReviewResult.InvalidVideoState -> throw BusinessException(ApiErrorCodes.STATUS_INVALID, "primary video must be UPLOADED")
        }
        val submission = try {
            mediaOrchestrationService.submitForVideo(approved.videoId, loginUser.userId, approved.reviewRecordId)
        } catch (ex: MediaClientException) {
            throw BusinessException(ApiErrorCodes.RESOURCE_PROCESSING, ex.message ?: "media service unavailable")
        } catch (ex: IllegalStateException) {
            throw BusinessException(ApiErrorCodes.RESOURCE_PROCESSING, ex.message ?: "media pipeline is processing")
        }
        return ReviewApproveResponse(
            tutorialId = tutorialId,
            videoId = approved.videoId,
            pipelineId = submission.pipelineId,
            videoStatus = "PROCESSING",
            pipelineStatus = submission.status,
        )
    }

    fun getWorkspace(tutorialId: Long): TutorialWorkspaceResponse {
        val snapshot = dataGateway.query.findMediaWorkspace(FindMediaWorkspaceQuery(tutorialId))
            ?: throw BusinessException(ApiErrorCodes.NOT_FOUND, "tutorial not found")
        val tutorial = snapshot.tutorial
        val video = snapshot.video
        val viewerUserId = currentUserIdOrNull()
        if (tutorial.status != "PUBLISHED" && viewerUserId != tutorial.authorUserId) {
            throw BusinessException(ApiErrorCodes.FORBIDDEN, "forbidden")
        }
        val author = dataGateway.query.findUserById(FindUserByIdQuery(tutorial.authorUserId))
            ?: throw BusinessException(ApiErrorCodes.NOT_FOUND, "author not found")
        val urls = listOfNotNull(tutorial.coverUrl, author.avatarUrl, video?.playbackUrl, tutorial.publicSourceUrl).toSet()
        val resources = dataGateway.query.findResourcesByUrls(FindResourcesByUrlsQuery(urls))
        val engagement = dataGateway.query.countTutorialEngagement(CountTutorialEngagementQuery(setOf(tutorialId)))
        val followerCount = dataGateway.query.countUserFollowers(CountUserFollowersQuery(setOf(tutorial.authorUserId)))[tutorial.authorUserId] ?: 0L
        val followed = viewerUserId?.let {
            dataGateway.query.findViewerFollowState(FindViewerFollowStateQuery(it, setOf(tutorial.authorUserId))).contains(tutorial.authorUserId)
        } ?: false
        val viewerState = viewerUserId?.let { userId ->
            val state = dataGateway.query.findViewerTutorialState(FindViewerTutorialStateQuery(userId, setOf(tutorialId)))
            val progress = dataGateway.query.findTutorialProgress(FindTutorialProgressQuery(userId, tutorialId))
            WorkspaceViewerStateDto(
                liked = state.likedTutorialIds.contains(tutorialId),
                saved = state.savedTutorialIds.contains(tutorialId),
                lastPositionMs = progress?.lastPositionMs ?: 0,
                progressPercent = progress?.progressPercent ?: 0.0,
                currentStepIndex = progress?.currentStepIndex,
            )
        }
        val sourceUrl = tutorial.publicSourceUrl
        val sourceResource = sourceUrl?.let { resources[it] ?: dataGateway.query.findResourceByUrl(FindResourceByUrlQuery(it)) }
        return TutorialWorkspaceResponse(
            tutorial = WorkspaceTutorialDto(
                id = tutorial.id,
                title = tutorial.title,
                summary = tutorial.summary,
                cover = tutorial.coverUrl?.let { ResourceRefDto(resources[it]?.id, it) },
                durationMs = video?.durationMs,
                publishedAt = tutorial.publishedAt?.toString(),
                stats = TutorialStatsDto(
                    viewCount = 0,
                    likeCount = engagement.likeCounts[tutorialId] ?: 0,
                    commentCount = engagement.commentCounts[tutorialId] ?: 0,
                    saveCount = engagement.saveCounts[tutorialId] ?: 0,
                ),
                status = tutorial.status,
                reviewStatus = tutorial.reviewStatus,
            ),
            author = WorkspaceAuthorDto(
                id = author.userId,
                nickname = author.nickname,
                avatar = author.avatarUrl?.let { ResourceRefDto(resources[it]?.id, it) },
                followerCount = followerCount,
                followed = followed,
            ),
            video = video?.let {
                WorkspaceVideoDto(
                    id = it.id,
                    resourceId = it.playbackUrl?.let { url -> resources[url]?.id },
                    status = it.status,
                    playbackType = it.playbackType,
                    playbackUrl = it.playbackUrl,
                    posterUrl = it.posterUrl,
                    durationMs = it.durationMs,
                    tracks = it.tracks.map { track ->
                        WorkspaceTrackDto(
                            srclang = track.language,
                            label = track.label,
                            kind = track.kind,
                            url = track.url,
                        )
                    },
                )
            },
            source = sourceUrl?.let {
                WorkspaceSourceDto(
                    resourceId = sourceResource?.id,
                    url = it,
                    contentType = sourceResource?.contentType ?: "text/markdown",
                    sha256 = sourceResource?.sha256,
                    updatedAt = tutorial.sourceUpdatedAt?.toString(),
                )
            },
            viewerState = viewerState,
        )
    }

    fun updateProgress(tutorialId: Long, request: ProgressPatchRequest): ProgressResponse {
        if (request.lastPositionMs < 0 || request.progressPercent < 0.0 || request.progressPercent > 1.0 || (request.currentStepIndex != null && request.currentStepIndex < 0)) {
            throw BusinessException(ApiErrorCodes.PROGRESS_PAYLOAD_INVALID, "progress payload invalid")
        }
        val userId = SecurityUtil.getCurrentUserId()
        val access = dataGateway.query.findTutorialAccess(FindTutorialAccessQuery(tutorialId))
            ?: throw BusinessException(ApiErrorCodes.NOT_FOUND, "tutorial not found")
        if (access.deleted || access.status != "PUBLISHED") throw BusinessException(ApiErrorCodes.FORBIDDEN, "forbidden")
        val updated = dataGateway.transaction.upsertTutorialProgress(
            UpsertTutorialProgressCommand(
                userId = userId,
                tutorialId = tutorialId,
                lastPositionMs = request.lastPositionMs,
                progressPercent = request.progressPercent,
                currentStepIndex = request.currentStepIndex,
            )
        ) as UpsertTutorialProgressResult.Updated
        return ProgressResponse(updated.tutorialId, updated.lastPositionMs, updated.progressPercent, updated.currentStepIndex, updated.updatedAt.toString())
    }

    fun listHomeTutorials(keyword: String?, sort: String?, page: Int, size: Int): PageResponse<HomeTutorialDto> {
        val normalizedSort = normalizeSort(sort)
        val viewerUserId = currentUserIdOrNull()
        val result = dataGateway.query.listHomeTutorials(ListHomeTutorialsQuery(keyword, normalizedSort, page, size))
        val tutorialIds = result.items.map { it.id }.toSet()
        val authorIds = result.items.map { it.authorUserId }.toSet()
        val users = authorIds.associateWith { dataGateway.query.findUserById(FindUserByIdQuery(it)) }
        val urls = result.items.flatMap { item -> listOfNotNull(item.coverUrl, users[item.authorUserId]?.avatarUrl) }.toSet()
        val resources = dataGateway.query.findResourcesByUrls(FindResourcesByUrlsQuery(urls))
        val engagement = dataGateway.query.countTutorialEngagement(CountTutorialEngagementQuery(tutorialIds))
        val viewer = viewerUserId?.let { dataGateway.query.findViewerTutorialState(FindViewerTutorialStateQuery(it, tutorialIds)) }
        val items = result.items.map { item ->
            val author = users[item.authorUserId]
            HomeTutorialDto(
                id = item.id,
                title = item.title,
                summary = item.summary,
                cover = item.coverUrl?.let { ResourceRefDto(resources[it]?.id, it) },
                durationMs = item.durationMs,
                publishedAt = item.publishedAt?.toString(),
                author = HomeAuthorDto(item.authorUserId, author?.nickname ?: "Unknown", author?.avatarUrl?.let { ResourceRefDto(resources[it]?.id, it) }),
                stats = TutorialStatsDto(
                    viewCount = 0,
                    likeCount = engagement.likeCounts[item.id] ?: 0,
                    commentCount = engagement.commentCounts[item.id] ?: 0,
                    saveCount = engagement.saveCounts[item.id] ?: 0,
                ),
                viewerState = viewer?.let { HomeViewerStateDto(it.likedTutorialIds.contains(item.id), it.savedTutorialIds.contains(item.id)) },
            )
        }
        return PageResponse(items, result.page, result.size, result.total, result.page.toLong() * result.size < result.total)
    }

    fun continueLearning(): ContinueLearningDto? {
        val userId = SecurityUtil.getCurrentUserId()
        val recent = dataGateway.query.listRecentProgress(ListRecentProgressQuery(userId, 20))
        if (recent.isEmpty()) return null
        val playable = dataGateway.query.findPlayableHomeTutorialsByIds(
            FindPlayableHomeTutorialsByIdsQuery(recent.map { it.tutorialId })
        )
        val progress = recent.firstOrNull { playable.containsKey(it.tutorialId) } ?: return null
        val tutorial = playable[progress.tutorialId] ?: return null
        val author = dataGateway.query.findUserById(FindUserByIdQuery(tutorial.authorUserId))
        val coverResource = tutorial.coverUrl?.let { dataGateway.query.findResourceByUrl(FindResourceByUrlQuery(it)) }
        val avatarResource = author?.avatarUrl?.let { dataGateway.query.findResourceByUrl(FindResourceByUrlQuery(it)) }
        return ContinueLearningDto(
            tutorialId = tutorial.id,
            title = tutorial.title,
            summary = tutorial.summary,
            cover = tutorial.coverUrl?.let { ResourceRefDto(coverResource?.id, it) },
            author = HomeAuthorDto(tutorial.authorUserId, author?.nickname ?: "Unknown", author?.avatarUrl?.let { ResourceRefDto(avatarResource?.id, it) }),
            durationMs = tutorial.durationMs,
            lastPositionMs = progress.lastPositionMs,
            progressPercent = progress.progressPercent,
            currentStepIndex = progress.currentStepIndex,
            updatedAt = progress.updatedAt?.toString() ?: progress.lastViewedAt?.toString(),
        )
    }

    private fun currentUserIdOrNull(): Long? {
        val principal = SecurityContextHolder.getContext().authentication?.principal
        return (principal as? com.meow.security.LoginUser)?.userId
    }

    private fun normalizeSort(sort: String?): String {
        val normalized = sort?.uppercase() ?: "RECOMMENDED"
        if (normalized !in ALLOWED_HOME_SORTS) {
            throw BusinessException(ApiErrorCodes.PARAM_INVALID, "invalid sort")
        }
        return normalized
    }

    private companion object {
        val ALLOWED_HOME_SORTS = setOf("RECOMMENDED", "LATEST", "HOT")
    }
}
