package com.meow.tutorial.service

import com.meow.common.exception.BusinessException
import com.meow.common.exception.ApiErrorCodes
import com.meow.common.util.SecurityUtil
import com.meow.gateway.DataGateway
import com.meow.gateway.query.CountTutorialEngagementQuery
import com.meow.gateway.query.CountUserFollowersQuery
import com.meow.gateway.query.FindResourceByUrlQuery
import com.meow.gateway.query.FindResourcesByUrlsQuery
import com.meow.gateway.query.FindAuthoringTutorialDetailQuery
import com.meow.gateway.query.FindAuthoringTutorialDetailResult
import com.meow.gateway.query.FindMediaWorkspaceQuery
import com.meow.gateway.query.FindPlayableHomeTutorialsByIdsQuery
import com.meow.gateway.query.FindTutorialAccessQuery
import com.meow.gateway.query.FindTutorialNoteQuery
import com.meow.gateway.query.FindTutorialProgressQuery
import com.meow.gateway.query.FindUserByIdQuery
import com.meow.gateway.query.FindUsersByIdsQuery
import com.meow.gateway.query.FindViewerFollowStateQuery
import com.meow.gateway.query.FindViewerTutorialStateQuery
import com.meow.gateway.query.ListCommentRepliesQuery
import com.meow.gateway.query.ListHomeTutorialsQuery
import com.meow.gateway.query.ListRecentProgressQuery
import com.meow.gateway.query.ListTutorialCommentsQuery
import com.meow.gateway.query.CountCommentRepliesQuery
import com.meow.gateway.query.ResourceSnapshot
import com.meow.gateway.query.UserAccountSnapshot
import com.meow.gateway.query.findMediaWorkspace
import com.meow.gateway.query.countTutorialEngagement
import com.meow.gateway.query.countUserFollowers
import com.meow.gateway.query.findResourceByUrl
import com.meow.gateway.query.findResourcesByUrls
import com.meow.gateway.query.findAuthoringTutorialDetail
import com.meow.gateway.query.findPlayableHomeTutorialsByIds
import com.meow.gateway.query.findTutorialAccess
import com.meow.gateway.query.findTutorialNote
import com.meow.gateway.query.findTutorialProgress
import com.meow.gateway.query.findUserById
import com.meow.gateway.query.findUsersByIds
import com.meow.gateway.query.findViewerFollowState
import com.meow.gateway.query.findViewerTutorialState
import com.meow.gateway.query.listCommentReplies
import com.meow.gateway.query.listHomeTutorials
import com.meow.gateway.query.listRecentProgress
import com.meow.gateway.query.listTutorialComments
import com.meow.gateway.query.countCommentReplies
import com.meow.gateway.transaction.ApproveTutorialReviewCommand
import com.meow.gateway.transaction.ApproveTutorialReviewResult
import com.meow.gateway.transaction.UpsertTutorialProgressCommand
import com.meow.gateway.transaction.UpsertTutorialProgressResult
import com.meow.gateway.transaction.UpsertWatchHistoryCommand
import com.meow.gateway.transaction.SetTutorialLikeCommand
import com.meow.gateway.transaction.SetTutorialNoteCommand
import com.meow.gateway.transaction.SetTutorialNoteResult
import com.meow.gateway.transaction.SetTutorialSaveCommand
import com.meow.gateway.transaction.SetUserFollowCommand
import com.meow.gateway.transaction.CreateCommentCommand
import com.meow.gateway.transaction.CreateCommentResult
import com.meow.gateway.transaction.DeleteCommentCommand
import com.meow.gateway.transaction.DeleteCommentResult
import com.meow.gateway.transaction.approveTutorialReview
import com.meow.review.service.AdminReviewService
import com.meow.gateway.transaction.createComment
import com.meow.gateway.transaction.deleteComment
import com.meow.gateway.transaction.setTutorialLike
import com.meow.gateway.transaction.setTutorialNote
import com.meow.gateway.transaction.setTutorialSave
import com.meow.gateway.transaction.setUserFollow
import com.meow.gateway.transaction.upsertTutorialProgress
import com.meow.gateway.transaction.upsertWatchHistory
import com.meow.oss.security.PrivateReadUrlSigner
import com.meow.security.CurrentUserStatusGuard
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
import com.meow.tutorial.dto.TutorialLikeResponse
import com.meow.tutorial.dto.TutorialNoteRequest
import com.meow.tutorial.dto.TutorialNoteResponse
import com.meow.tutorial.dto.TutorialSaveResponse
import com.meow.tutorial.dto.UserFollowResponse
import com.meow.tutorial.dto.CanvasCommentDto
import com.meow.tutorial.dto.CommentAuthorDto
import com.meow.tutorial.dto.CreateCommentRequest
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
    private val privateReadUrlSigner: PrivateReadUrlSigner,
    private val currentUserStatusGuard: CurrentUserStatusGuard,
    private val adminReviewService: AdminReviewService,
) {
    fun approveReview(tutorialId: Long): ReviewApproveResponse {
        val loginUser = SecurityUtil.getCurrentLoginUser()
        if (loginUser.authorities.none { it.authority == "ROLE_ADMIN" }) {
            throw BusinessException(ApiErrorCodes.FORBIDDEN, "admin role is required")
        }
        validateApproveReadiness(tutorialId, loginUser.userId)
        val approved = when (val result = dataGateway.transaction.approveTutorialReview(
            ApproveTutorialReviewCommand(tutorialId, loginUser.userId, true)
        )) {
            is ApproveTutorialReviewResult.Approved -> result
            ApproveTutorialReviewResult.TutorialNotFound -> throw BusinessException(ApiErrorCodes.NOT_FOUND, "tutorial not found")
            ApproveTutorialReviewResult.Forbidden -> throw BusinessException(ApiErrorCodes.FORBIDDEN, "admin role is required")
            ApproveTutorialReviewResult.PrimaryVideoNotFound -> throw BusinessException(ApiErrorCodes.RESOURCE_NOT_READY, "primary video not found")
            ApproveTutorialReviewResult.InvalidVideoState -> throw BusinessException(ApiErrorCodes.RESOURCE_NOT_READY, "primary video must be READY")
            ApproveTutorialReviewResult.PlaybackNotReady -> throw BusinessException(ApiErrorCodes.RESOURCE_NOT_READY, "primary video playbackUrl is not ready")
            ApproveTutorialReviewResult.DurationNotReady -> throw BusinessException(ApiErrorCodes.RESOURCE_NOT_READY, "primary video duration is not ready")
            ApproveTutorialReviewResult.SourceNotReady -> throw BusinessException(ApiErrorCodes.RESOURCE_NOT_READY, "source not ready")
            ApproveTutorialReviewResult.SubtitleInvalid -> throw BusinessException(ApiErrorCodes.RESOURCE_NOT_READY, "subtitle invalid")
            ApproveTutorialReviewResult.InvalidReviewState -> throw BusinessException(ApiErrorCodes.STATUS_INVALID, "tutorial review status must be PENDING_REVIEW")
        }
        val detail = when (val result = dataGateway.query.findAuthoringTutorialDetail(FindAuthoringTutorialDetailQuery(tutorialId, loginUser.userId, true))) {
            is FindAuthoringTutorialDetailResult.Found -> result.detail
            FindAuthoringTutorialDetailResult.NotFound -> throw BusinessException(ApiErrorCodes.NOT_FOUND, "tutorial not found")
            FindAuthoringTutorialDetailResult.Forbidden -> throw BusinessException(ApiErrorCodes.FORBIDDEN, "admin role is required")
        }
        return ReviewApproveResponse(
            id = tutorialId,
            tutorialId = tutorialId,
            status = detail.status,
            reviewStatus = detail.reviewStatus,
            publishedAt = detail.publishedAt?.toString(),
            videoId = approved.videoId,
            pipelineId = "",
            videoStatus = approved.videoStatus,
            pipelineStatus = "",
        )
    }

    private fun validateApproveReadiness(tutorialId: Long, actorUserId: Long) {
        val detail = when (val result = dataGateway.query.findAuthoringTutorialDetail(FindAuthoringTutorialDetailQuery(tutorialId, actorUserId, true))) {
            is FindAuthoringTutorialDetailResult.Found -> result.detail
            FindAuthoringTutorialDetailResult.NotFound -> throw BusinessException(ApiErrorCodes.NOT_FOUND, "tutorial not found")
            FindAuthoringTutorialDetailResult.Forbidden -> throw BusinessException(ApiErrorCodes.FORBIDDEN, "admin role is required")
        }
        if (detail.reviewStatus != "PENDING_REVIEW") {
            throw BusinessException(ApiErrorCodes.STATUS_INVALID, "tutorial review status must be PENDING_REVIEW")
        }
        val video = detail.primaryVideo ?: throw BusinessException(ApiErrorCodes.RESOURCE_NOT_READY, "primary video not found")
        if (video.status == "PROCESSING") throw BusinessException(ApiErrorCodes.RESOURCE_PROCESSING, "resource processing")
        if (video.status != "READY") throw BusinessException(ApiErrorCodes.RESOURCE_NOT_READY, "primary video must be READY")
        if (video.playbackUrl.isNullOrBlank()) throw BusinessException(ApiErrorCodes.RESOURCE_NOT_READY, "primary video playbackUrl is not ready")
        if (video.durationMs == null) throw BusinessException(ApiErrorCodes.RESOURCE_NOT_READY, "primary video duration is not ready")
        if (detail.sourceUrl.isNullOrBlank() || detail.source?.status != "READY") {
            throw BusinessException(ApiErrorCodes.RESOURCE_NOT_READY, "source not ready")
        }
        if (detail.tracks.any { it.kind == "SUBTITLE" && (it.rawUrl != null || it.vttUrl != null) && it.status != "READY" }) {
            throw BusinessException(ApiErrorCodes.RESOURCE_NOT_READY, "subtitle invalid")
        }
        val structureCheck = adminReviewService.structureCheck(tutorialId)
        val firstError = structureCheck.issues.firstOrNull { it.level == "ERROR" }
        if (firstError != null) {
            throw BusinessException(ApiErrorCodes.PARAM_INVALID, firstError.message)
        }
    }

    fun getWorkspace(tutorialId: Long): TutorialWorkspaceResponse {
        val snapshot = dataGateway.query.findMediaWorkspace(FindMediaWorkspaceQuery(tutorialId))
            ?: throw BusinessException(ApiErrorCodes.NOT_FOUND, "tutorial not found")
        val tutorial = snapshot.tutorial
        val video = snapshot.video
        val viewerUserId = currentUserIdOrNull()
        if (tutorial.deleted || !isPubliclyPlayable(tutorial, video)) {
            throw BusinessException(ApiErrorCodes.NOT_FOUND, "tutorial not found")
        }
        val author = dataGateway.query.findUserById(FindUserByIdQuery(tutorial.authorUserId))
            ?: throw BusinessException(ApiErrorCodes.NOT_FOUND, "author not found")
        val canonicalSourceUrl = tutorial.publicSourceUrl ?: tutorial.sourceUrl?.takeIf { tutorial.status == "PUBLISHED" }
        val urls = listOfNotNull(tutorial.coverUrl, author.avatarUrl, video?.playbackUrl, canonicalSourceUrl).toSet()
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
        val sourceUrl = tutorial.publicSourceUrl ?: tutorial.sourceUrl?.takeIf { tutorial.status == "PUBLISHED" }?.let { signPrivateReadUrl(it) }
        val sourceResource = canonicalSourceUrl?.let { resources[it] ?: dataGateway.query.findResourceByUrl(FindResourceByUrlQuery(it)) }
        if (viewerUserId != null) {
            val lastPositionMs = viewerState?.lastPositionMs ?: 0
            dataGateway.transaction.upsertWatchHistory(
                UpsertWatchHistoryCommand(
                    userId = viewerUserId,
                    tutorialId = tutorialId,
                    positionMs = lastPositionMs,
                    currentStepIndex = viewerState?.currentStepIndex,
                ),
            )
        }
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
        if (access.deleted || access.status != "PUBLISHED" || access.reviewStatus != "APPROVED" || !access.publiclyPlayable) {
            throw BusinessException(ApiErrorCodes.NOT_FOUND, "tutorial not found")
        }
        val updated = dataGateway.transaction.upsertTutorialProgress(
            UpsertTutorialProgressCommand(
                userId = userId,
                tutorialId = tutorialId,
                lastPositionMs = request.lastPositionMs,
                progressPercent = request.progressPercent,
                currentStepIndex = request.currentStepIndex,
            )
        ) as UpsertTutorialProgressResult.Updated
        dataGateway.transaction.upsertWatchHistory(
            UpsertWatchHistoryCommand(
                userId = userId,
                tutorialId = tutorialId,
                positionMs = request.lastPositionMs,
                currentStepIndex = request.currentStepIndex,
            ),
        )
        return ProgressResponse(updated.tutorialId, updated.lastPositionMs, updated.progressPercent, updated.currentStepIndex, updated.updatedAt.toString())
    }

    fun getTutorialNote(tutorialId: Long): TutorialNoteResponse? {
        val userId = SecurityUtil.getCurrentUserId()
        ensureTutorialPlayable(tutorialId)
        return dataGateway.query.findTutorialNote(FindTutorialNoteQuery(userId, tutorialId))?.toTutorialNoteResponse()
    }

    fun saveTutorialNote(tutorialId: Long, request: TutorialNoteRequest): TutorialNoteResponse? {
        val trimmedContentType = request.contentType.trim().uppercase()
        if (trimmedContentType !in setOf("MARKDOWN", "HTML", "TEXT")) {
            throw BusinessException(ApiErrorCodes.PARAM_INVALID, "note contentType invalid")
        }
        if (request.content.isBlank()) {
            ensureTutorialPlayable(tutorialId)
            val deleted = dataGateway.transaction.setTutorialNote(
                SetTutorialNoteCommand(
                    userId = SecurityUtil.getCurrentUserId(),
                    tutorialId = tutorialId,
                    content = "",
                    contentType = trimmedContentType,
                ),
            )
            return when (deleted) {
                is SetTutorialNoteResult.Deleted -> null
                is SetTutorialNoteResult.Updated -> deleted.note.toTutorialNoteResponse()
            }
        }
        if (request.content.length > 20000) {
            throw BusinessException(ApiErrorCodes.NOTE_CONTENT_INVALID, "note content too long")
        }
        ensureTutorialPlayable(tutorialId)
        return when (
            val result = dataGateway.transaction.setTutorialNote(
                SetTutorialNoteCommand(
                    userId = SecurityUtil.getCurrentUserId(),
                    tutorialId = tutorialId,
                    content = request.content,
                    contentType = trimmedContentType,
                ),
            )
        ) {
            is SetTutorialNoteResult.Deleted -> null
            is SetTutorialNoteResult.Updated -> result.note.toTutorialNoteResponse()
        }
    }

    fun likeTutorial(tutorialId: Long): TutorialLikeResponse = setTutorialLike(tutorialId, true)

    fun unlikeTutorial(tutorialId: Long): TutorialLikeResponse = setTutorialLike(tutorialId, false)

    fun saveTutorial(tutorialId: Long): TutorialSaveResponse = setTutorialSave(tutorialId, true)

    fun unsaveTutorial(tutorialId: Long): TutorialSaveResponse = setTutorialSave(tutorialId, false)

    fun followUser(targetUserId: Long): UserFollowResponse = setUserFollow(targetUserId, true)

    fun unfollowUser(targetUserId: Long): UserFollowResponse = setUserFollow(targetUserId, false)

    fun listComments(tutorialId: Long, page: Int, size: Int): PageResponse<CanvasCommentDto> {
        requirePublishedTutorial(tutorialId)
        val normalizedPage = page.coerceAtLeast(1)
        val normalizedSize = size.coerceIn(1, 100)
        val result = dataGateway.query.listTutorialComments(ListTutorialCommentsQuery(tutorialId, normalizedPage, normalizedSize))
        val rootIds = result.items.mapNotNull { it.id }.toSet()
        val replies = dataGateway.query.listCommentReplies(ListCommentRepliesQuery(rootIds))
        val replyCounts = dataGateway.query.countCommentReplies(CountCommentRepliesQuery(rootIds))
        val embeddedReplies = replies.groupBy { requireNotNull(it.rootId) }.mapValues { (_, value) -> value.take(3) }
        val authors = loadCommentAuthors(result.items + replies)
        val resources = loadAvatarResources(authors)
        return PageResponse(
            items = result.items.map { comment ->
                comment.toCommentDto(authors, resources, replyCounts[requireNotNull(comment.id)] ?: 0, embeddedReplies[comment.id].orEmpty())
            },
            page = normalizedPage,
            size = normalizedSize,
            total = result.total,
            hasNext = normalizedPage.toLong() * normalizedSize < result.total,
        )
    }

    fun createComment(tutorialId: Long, request: CreateCommentRequest): CanvasCommentDto {
        currentUserStatusGuard.requireCurrentActiveUser()
        requirePublishedTutorial(tutorialId)
        val content = request.content.trim()
        if (content.isBlank() || content.length > COMMENT_CONTENT_MAX_LENGTH) {
            throw BusinessException(ApiErrorCodes.COMMENT_CONTENT_INVALID, "comment content invalid")
        }
        val userId = SecurityUtil.getCurrentUserId()
        val comment = when (val result = dataGateway.transaction.createComment(CreateCommentCommand(tutorialId, userId, request.parentId, content))) {
            is CreateCommentResult.Created -> result.comment
            CreateCommentResult.ParentInvalid -> throw BusinessException(ApiErrorCodes.COMMENT_PARENT_INVALID, "comment parent invalid")
        }
        val authors = loadCommentAuthors(listOf(comment))
        val resources = loadAvatarResources(authors)
        return comment.toCommentDto(authors, resources, 0, emptyList())
    }

    fun deleteComment(tutorialId: Long, commentId: Long) {
        val loginUser = SecurityUtil.getCurrentLoginUser()
        currentUserStatusGuard.requireCurrentActiveUser()
        requirePublishedTutorial(tutorialId)
        when (
            dataGateway.transaction.deleteComment(
                DeleteCommentCommand(
                    tutorialId = tutorialId,
                    commentId = commentId,
                    actorUserId = loginUser.userId,
                    actorIsAdmin = loginUser.authorities.any { it.authority == "ROLE_ADMIN" },
                ),
            )
        ) {
            is DeleteCommentResult.Deleted -> Unit
            DeleteCommentResult.NotFound -> throw BusinessException(ApiErrorCodes.NOT_FOUND, "comment not found")
            DeleteCommentResult.Forbidden -> throw BusinessException(ApiErrorCodes.FORBIDDEN, "comment delete forbidden")
        }
    }

    private fun setTutorialLike(tutorialId: Long, liked: Boolean): TutorialLikeResponse {
        val userId = SecurityUtil.getCurrentUserId()
        requirePublishedTutorial(tutorialId)
        dataGateway.transaction.setTutorialLike(SetTutorialLikeCommand(userId, tutorialId, liked))
        val likeCount = dataGateway.query.countTutorialEngagement(CountTutorialEngagementQuery(setOf(tutorialId))).likeCounts[tutorialId] ?: 0
        return TutorialLikeResponse(tutorialId, liked, likeCount)
    }

    private fun setTutorialSave(tutorialId: Long, saved: Boolean): TutorialSaveResponse {
        val userId = SecurityUtil.getCurrentUserId()
        requirePublishedTutorial(tutorialId)
        dataGateway.transaction.setTutorialSave(SetTutorialSaveCommand(userId, tutorialId, saved))
        val saveCount = dataGateway.query.countTutorialEngagement(CountTutorialEngagementQuery(setOf(tutorialId))).saveCounts[tutorialId] ?: 0
        return TutorialSaveResponse(tutorialId, saved, saveCount)
    }

    private fun setUserFollow(targetUserId: Long, followed: Boolean): UserFollowResponse {
        val userId = SecurityUtil.getCurrentUserId()
        if (userId == targetUserId) {
            throw BusinessException(ApiErrorCodes.SELF_OPERATION_NOT_ALLOWED, "self operation is not allowed")
        }
        dataGateway.query.findUserById(FindUserByIdQuery(targetUserId))
            ?: throw BusinessException(ApiErrorCodes.NOT_FOUND, "user not found")
        dataGateway.transaction.setUserFollow(SetUserFollowCommand(userId, targetUserId, followed))
        val followerCount = dataGateway.query.countUserFollowers(CountUserFollowersQuery(setOf(targetUserId)))[targetUserId] ?: 0
        return UserFollowResponse(targetUserId, followed, followerCount)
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

    private fun ensureTutorialPlayable(tutorialId: Long) {
        val access = dataGateway.query.findTutorialAccess(FindTutorialAccessQuery(tutorialId))
            ?: throw BusinessException(ApiErrorCodes.NOT_FOUND, "tutorial not found")
        if (access.deleted || access.status != "PUBLISHED" || access.reviewStatus != "APPROVED" || !access.publiclyPlayable) {
            throw BusinessException(ApiErrorCodes.NOT_FOUND, "tutorial not found")
        }
    }

    private fun com.meow.record.entity.UserNote.toTutorialNoteResponse() = TutorialNoteResponse(
        id = requireNotNull(id),
        tutorialId = tutorialId,
        content = content,
        contentType = contentType,
        updatedAt = requireNotNull(updatedAt).toString(),
    )

    private fun requirePublishedTutorial(tutorialId: Long) {
        val access = dataGateway.query.findTutorialAccess(FindTutorialAccessQuery(tutorialId))
            ?: throw BusinessException(ApiErrorCodes.NOT_FOUND, "tutorial not found")
        if (access.deleted || access.status != "PUBLISHED" || access.reviewStatus != "APPROVED") {
            throw BusinessException(ApiErrorCodes.NOT_FOUND, "tutorial not found")
        }
        if (!access.publiclyPlayable) {
            throw BusinessException(ApiErrorCodes.NOT_FOUND, "tutorial not found")
        }
    }

    private fun loadCommentAuthors(comments: List<com.meow.content.entity.Comments>): Map<Long, UserAccountSnapshot> =
        dataGateway.query.findUsersByIds(FindUsersByIdsQuery(comments.map { it.authorUserId }.toSet()))

    private fun loadAvatarResources(authors: Map<Long, UserAccountSnapshot>): Map<String, ResourceSnapshot> =
        dataGateway.query.findResourcesByUrls(FindResourcesByUrlsQuery(authors.values.mapNotNull { it.avatarUrl }.toSet()))

    private fun com.meow.content.entity.Comments.toCommentDto(
        authors: Map<Long, UserAccountSnapshot>,
        resources: Map<String, ResourceSnapshot>,
        replyCount: Long,
        replies: List<com.meow.content.entity.Comments>,
    ): CanvasCommentDto {
        val author = authors[authorUserId]
        val commentId = requireNotNull(id)
        return CanvasCommentDto(
            id = commentId,
            content = content,
            createdAt = createdAt?.toString(),
            parentId = parentId,
            rootId = rootId ?: commentId,
            replyCount = replyCount,
            author = CommentAuthorDto(
                id = authorUserId,
                nickname = author?.nickname ?: "Unknown",
                avatar = author?.avatarUrl?.let { ResourceRefDto(resources[it]?.id, it) },
            ),
            replies = replies.map { reply -> reply.toCommentDto(authors, resources, 0, emptyList()) },
        )
    }

    private fun currentUserIdOrNull(): Long? {
        val principal = SecurityContextHolder.getContext().authentication?.principal
        return (principal as? com.meow.security.LoginUser)?.userId
    }

    private fun isPubliclyPlayable(
        tutorial: com.meow.gateway.query.WorkspaceTutorialSnapshot,
        video: com.meow.gateway.query.WorkspaceVideoSnapshot?,
    ): Boolean =
        tutorial.status == "PUBLISHED" &&
            tutorial.reviewStatus == "APPROVED" &&
            video?.status == "READY" &&
            !video.playbackUrl.isNullOrBlank()

    private fun signPrivateReadUrl(url: String): String {
        val (bucket, key) = parseFileUrl(url)
        if (bucket.lowercase() == "public") {
            return url
        }
        val (signature, expiresAt) = privateReadUrlSigner.createSignature(bucket, key, null)
        return "$url?expires=$expiresAt&sign=$signature"
    }

    private fun parseFileUrl(url: String): Pair<String, String> {
        val rest = url.removePrefix("/file/")
        return rest.substringBefore('/') to rest.substringAfter('/')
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
        const val COMMENT_CONTENT_MAX_LENGTH = 2000
    }
}
