package com.meow.tutorial.authoring.service

import com.meow.common.exception.ApiErrorCodes
import com.meow.common.exception.BusinessException
import com.meow.common.util.SecurityUtil
import com.meow.gateway.DataGateway
import com.meow.gateway.query.AuthoringTutorialDetailSnapshot
import com.meow.gateway.query.FindAuthoringTutorialDetailQuery
import com.meow.gateway.query.FindAuthoringTutorialDetailResult
import com.meow.gateway.query.FindResourceByUrlQuery
import com.meow.gateway.query.FindUserByIdQuery
import com.meow.gateway.query.FindLatestMediaPipelineByVideoQuery
import com.meow.gateway.query.ListMyTutorialsQuery
import com.meow.gateway.query.ResourceSnapshot
import com.meow.gateway.query.findAuthoringTutorialDetail
import com.meow.gateway.query.findResourceByUrl
import com.meow.gateway.query.findUserById
import com.meow.gateway.query.findLatestMediaPipelineByVideo
import com.meow.gateway.query.listMyTutorials
import com.meow.gateway.transaction.CreateMediaPipelineCommand
import com.meow.gateway.transaction.CreateMediaPipelineResult
import com.meow.gateway.transaction.CreateTutorialDraftCommand
import com.meow.gateway.transaction.DeleteTutorialDraftCommand
import com.meow.gateway.transaction.MarkMediaPipelineFailedCommand
import com.meow.gateway.transaction.MarkMediaPipelineQueuedCommand
import com.meow.gateway.transaction.MarkVideoMediaFailedCommand
import com.meow.gateway.transaction.RejectTutorialReviewCommand
import com.meow.gateway.transaction.SubmitTutorialReviewCommand
import com.meow.gateway.transaction.TutorialDraftMutationResult
import com.meow.gateway.transaction.UpdateTutorialDraftCommand
import com.meow.gateway.transaction.UpsertTutorialSourceCommand
import com.meow.gateway.transaction.WithdrawTutorialReviewCommand
import com.meow.gateway.transaction.WithdrawTutorialToDraftCommand
import com.meow.gateway.transaction.createMediaPipeline
import com.meow.gateway.transaction.createTutorialDraft
import com.meow.gateway.transaction.deleteTutorialDraft
import com.meow.gateway.transaction.markMediaPipelineFailed
import com.meow.gateway.transaction.markMediaPipelineQueued
import com.meow.gateway.transaction.markVideoMediaFailed
import com.meow.gateway.transaction.rejectTutorialReview
import com.meow.gateway.transaction.submitTutorialReview
import com.meow.gateway.transaction.updateTutorialDraft
import com.meow.gateway.transaction.upsertTutorialSource
import com.meow.gateway.transaction.withdrawTutorialReview
import com.meow.gateway.transaction.withdrawTutorialToDraft
import com.meow.media.client.exception.MediaClientException
import com.meow.media.config.MediaProperties
import com.meow.media.orchestration.MediaOrchestrationService
import com.meow.oss.security.PrivateReadUrlSigner
import com.meow.tutorial.authoring.dto.AuthoringPrimaryVideo
import com.meow.tutorial.authoring.dto.AuthoringPipelineDTO
import com.meow.tutorial.authoring.dto.AuthoringResourceRef
import com.meow.tutorial.authoring.dto.AuthoringTrack
import com.meow.tutorial.authoring.dto.AuthoringCommunityDTO
import com.meow.tutorial.authoring.dto.AuthoringTutorialDetailResponse
import com.meow.tutorial.authoring.dto.AuthoringTutorialListItemDTO
import com.meow.tutorial.authoring.dto.AuthoringTutorialListResponse
import com.meow.tutorial.authoring.dto.AuthoringVideoSummaryDTO
import com.meow.tutorial.authoring.dto.CreateTutorialDraftRequest
import com.meow.tutorial.authoring.dto.RejectTutorialReviewRequest
import com.meow.tutorial.authoring.dto.SourceResponse
import com.meow.tutorial.authoring.dto.SourceValidationResultDTO
import com.meow.tutorial.authoring.dto.SubmitReviewResponse
import com.meow.tutorial.authoring.dto.TranscodeStatusDTO
import com.meow.tutorial.authoring.dto.UpdateTutorialDraftRequest
import com.meow.tutorial.authoring.dto.ValidationIssueDTO
import com.meow.tutorial.dto.ResourceRefDto
import com.meow.tutorial.dto.TutorialStatsDto
import com.meow.tutorial.dto.TutorialWorkspaceResponse
import com.meow.tutorial.dto.WorkspaceAuthorDto
import com.meow.tutorial.dto.WorkspaceSourceDto
import com.meow.tutorial.dto.WorkspaceTrackDto
import com.meow.tutorial.dto.WorkspaceTutorialDto
import com.meow.tutorial.dto.WorkspaceVideoDto
import com.meow.tutorial.dto.WorkspaceViewerStateDto
import com.meow.resource.service.StorageObjectClient
import com.meow.security.CurrentUserStatusGuard
import java.security.MessageDigest
import org.springframework.stereotype.Service

@Service
class TutorialAuthoringService(
    private val dataGateway: DataGateway,
    private val storageObjectClient: StorageObjectClient,
    private val mediaOrchestrationService: MediaOrchestrationService,
    private val mediaProperties: MediaProperties,
    private val privateReadUrlSigner: PrivateReadUrlSigner,
    private val currentUserStatusGuard: CurrentUserStatusGuard,
) {
    fun createDraft(request: CreateTutorialDraftRequest): AuthoringTutorialDetailResponse {
        currentUserStatusGuard.requireCurrentActiveUser()
        val actor = currentActor()
        val communityId = request.communityId ?: throw invalid("communityId is required")
        val title = validateTitle(request.title)
        val summary = validateRequiredSummary(request.summary)
        val result = dataGateway.transaction.createTutorialDraft(
            CreateTutorialDraftCommand(actor.userId, actor.isAdmin, communityId, title, summary)
        )
        val snapshot = mutationOrThrow(result)
        return detail(snapshot.tutorialId)
    }

    fun updateDraft(tutorialId: Long, request: UpdateTutorialDraftRequest): AuthoringTutorialDetailResponse {
        currentUserStatusGuard.requireCurrentActiveUser()
        val actor = currentActor()
        request.communityId?.let { if (it <= 0) throw invalid("communityId is invalid") }
        val title = request.title?.let { validateTitle(it) }
        val summary = request.summary?.let { validateOptionalSummary(it) }
        val result = dataGateway.transaction.updateTutorialDraft(
            UpdateTutorialDraftCommand(
                tutorialId = tutorialId,
                actorUserId = actor.userId,
                actorIsAdmin = actor.isAdmin,
                communityId = request.communityId,
                title = title,
                summary = summary,
                summaryPresent = request.summary != null,
            )
        )
        val snapshot = mutationOrThrow(result)
        return detail(snapshot.tutorialId)
    }

    fun listMine(
        status: String?,
        reviewStatus: String?,
        keyword: String?,
        page: Int,
        size: Int,
        sort: String,
    ): AuthoringTutorialListResponse {
        val actor = currentActor()
        val normalizedStatus = status?.takeIf { it.isNotBlank() }?.uppercase()?.also { if (it !in TUTORIAL_STATUSES && it != "ALL") throw invalid("status is invalid") }?.takeIf { it != "ALL" }
        val normalizedReviewStatus = reviewStatus?.takeIf { it.isNotBlank() }?.also { if (it !in REVIEW_STATUSES) throw invalid("reviewStatus is invalid") }
        if (page < 1 || size !in 1..100) throw invalid("page or size is invalid")
        if (sort !in SORTS) throw invalid("sort is invalid")
        val result = dataGateway.query.listMyTutorials(
            ListMyTutorialsQuery(
                actorUserId = actor.userId,
                actorIsAdmin = actor.isAdmin,
                status = normalizedStatus,
                reviewStatus = normalizedReviewStatus,
                keyword = keyword,
                page = page,
                size = size,
                sort = sort,
            )
        )
        return AuthoringTutorialListResponse(
            items = result.items.mapNotNull { it.toListItemOrNull() },
            page = result.page,
            size = result.size,
            total = result.total,
            hasNext = result.page.toLong() * result.size < result.total,
        )
    }

    fun detail(tutorialId: Long): AuthoringTutorialDetailResponse {
        val actor = currentActor()
        return when (val result = dataGateway.query.findAuthoringTutorialDetail(FindAuthoringTutorialDetailQuery(tutorialId, actor.userId, actor.isAdmin))) {
            is FindAuthoringTutorialDetailResult.Found -> result.detail.toResponseStrict()
            FindAuthoringTutorialDetailResult.NotFound -> throw BusinessException(ApiErrorCodes.NOT_FOUND, "tutorial not found")
            FindAuthoringTutorialDetailResult.Forbidden -> throw BusinessException(ApiErrorCodes.FORBIDDEN, "forbidden")
        }
    }

    fun submitReview(tutorialId: Long): SubmitReviewResponse {
        currentUserStatusGuard.requireCurrentActiveUser()
        val actor = currentActor()
        validateSourceForSubmit(tutorialId)
        mutationOrThrow(dataGateway.transaction.submitTutorialReview(SubmitTutorialReviewCommand(tutorialId, actor.userId, actor.isAdmin)))
        return detail(tutorialId).toReviewStateResponse()
    }

    fun withdrawReview(tutorialId: Long): SubmitReviewResponse {
        currentUserStatusGuard.requireCurrentActiveUser()
        val actor = currentActor()
        mutationOrThrow(
            dataGateway.transaction.withdrawTutorialReview(WithdrawTutorialReviewCommand(tutorialId, actor.userId, actor.isAdmin)),
            invalidStatusMessage = "current tutorial status does not allow withdraw",
        )
        return detail(tutorialId).toReviewStateResponse()
    }

    fun withdrawToDraft(tutorialId: Long): SubmitReviewResponse {
        currentUserStatusGuard.requireCurrentActiveUser()
        val actor = currentActor()
        val snapshot = mutationOrThrow(
            dataGateway.transaction.withdrawTutorialToDraft(WithdrawTutorialToDraftCommand(tutorialId, actor.userId, actor.isAdmin))
        )
        return snapshot.toReviewStateResponse()
    }

    fun rejectReview(tutorialId: Long, request: RejectTutorialReviewRequest): SubmitReviewResponse {
        val actor = currentActor()
        val reason = validateReason(request.reason)
        mutationOrThrow(dataGateway.transaction.rejectTutorialReview(RejectTutorialReviewCommand(tutorialId, actor.userId, actor.isAdmin, reason)))
        return detail(tutorialId).toReviewStateResponse()
    }

    fun deleteDraft(tutorialId: Long) {
        currentUserStatusGuard.requireCurrentActiveUser()
        val actor = currentActor()
        mutationOrThrow(
            dataGateway.transaction.deleteTutorialDraft(DeleteTutorialDraftCommand(tutorialId, actor.userId, actor.isAdmin)),
            invalidStatusMessage = "only draft or withdrawn tutorial can be deleted",
        )
    }

    fun getSource(tutorialId: Long): SourceResponse {
        val detail = detail(tutorialId)
        val sourceUrl = detail.sourceUrl
            ?: return SourceResponse(
                tutorialId = tutorialId,
                sourceUrl = null,
                content = "",
                contentType = "text/markdown",
                sha256 = null,
                updatedAt = detail.updatedAt,
            )
        return SourceResponse(
            tutorialId = tutorialId,
            sourceUrl = sourceUrl,
            content = readSourceTextOrNotReady(sourceUrl),
            contentType = detail.source?.contentType ?: "text/markdown",
            sha256 = detail.source?.sha256,
            updatedAt = detail.source?.updatedAt ?: detail.updatedAt,
        )
    }

    fun putSource(tutorialId: Long, content: String?): SourceResponse {
        currentUserStatusGuard.requireCurrentActiveUser()
        val actor = currentActor()
        val text = validateSourceContent(content)
        val detail = when (val result = dataGateway.query.findAuthoringTutorialDetail(FindAuthoringTutorialDetailQuery(tutorialId, actor.userId, actor.isAdmin))) {
            is FindAuthoringTutorialDetailResult.Found -> result.detail
            FindAuthoringTutorialDetailResult.NotFound -> throw BusinessException(ApiErrorCodes.NOT_FOUND, "tutorial not found")
            FindAuthoringTutorialDetailResult.Forbidden -> throw BusinessException(ApiErrorCodes.FORBIDDEN, "forbidden")
        }
        if (!detail.canEnterEditMode()) {
            throw BusinessException(ApiErrorCodes.STATUS_INVALID, "tutorial is not editable")
        }
        val sourceUrl = "/file/private/tutorials/$tutorialId/source/tutorial.md"
        val head = storageObjectClient.putText(sourceUrl, "text/markdown", text)
        mutationOrThrow(
            dataGateway.transaction.upsertTutorialSource(
                UpsertTutorialSourceCommand(
                    tutorialId = tutorialId,
                    actorUserId = actor.userId,
                    actorIsAdmin = actor.isAdmin,
                    sourceUrl = sourceUrl,
                    contentType = "text/markdown",
                    sizeBytes = head.sizeBytes,
                    sha256 = head.sha256 ?: sha256(text),
                )
            )
        )
        return getSource(tutorialId)
    }

    fun validateSource(tutorialId: Long, content: String?): SourceValidationResultDTO {
        val detail = detail(tutorialId)
        val text = content ?: detail.sourceUrl?.let { storageObjectClient.readText(it, MAX_SOURCE_BYTES) }.orEmpty()
        return validateMarkdown(text, detail.validationContext(enforceReadyVideo = false))
    }

    fun transcode(tutorialId: Long, videoId: Long): TranscodeStatusDTO {
        currentUserStatusGuard.requireCurrentActiveUser()
        val actor = currentActor()
        val detail = detail(tutorialId)
        val video = requireVideo(detail, videoId)
        if (!detail.canEnterEditMode()) {
            throw BusinessException(ApiErrorCodes.STATUS_INVALID, "tutorial is not editable")
        }
        if (video.status == "PROCESSING") throw BusinessException(ApiErrorCodes.RESOURCE_PROCESSING, "resource processing")
        if (video.status !in setOf("UPLOADED", "FAILED")) throw BusinessException(ApiErrorCodes.STATUS_INVALID, "video status invalid")
        if (video.sourceUrl.isNullOrBlank()) throw BusinessException(ApiErrorCodes.UPLOAD_NOT_COMPLETED, "raw video upload not completed")
        if (mediaProperties.enabled) {
            try {
                mediaOrchestrationService.submitForVideo(videoId, actor.userId, null)
            } catch (ex: MediaClientException) {
                throw BusinessException(ApiErrorCodes.RESOURCE_PROCESSING, ex.message ?: "media submit failed")
            } catch (ex: IllegalStateException) {
                throw BusinessException(ApiErrorCodes.RESOURCE_PROCESSING, ex.message ?: "media pipeline is processing")
            }
        } else {
            fallbackTranscode(tutorialId, videoId, requireNotNull(video.sourceUrl), actor.userId)
        }
        return transcodeStatus(tutorialId, videoId)
    }

    fun retryTranscode(tutorialId: Long, videoId: Long): TranscodeStatusDTO {
        val status = transcodeStatus(tutorialId, videoId)
        if (status.status != "FAILED" && status.pipelineStatus != "FAILED") {
            throw BusinessException(ApiErrorCodes.STATUS_INVALID, "video is not retryable")
        }
        return transcode(tutorialId, videoId)
    }

    fun transcodeStatus(tutorialId: Long, videoId: Long): TranscodeStatusDTO {
        val detail = detail(tutorialId)
        val video = requireVideo(detail, videoId)
        val pipeline = latestKnownPipeline(videoId)
        val pipelineDto = pipeline?.let {
            AuthoringPipelineDTO(
                pipelineId = it.pipelineId,
                status = it.status,
                errorMessage = it.errorMessage,
                submittedAt = video.mediaSubmittedAt,
                completedAt = video.mediaCompletedAt,
            )
        }
        return TranscodeStatusDTO(
            tutorialId = tutorialId,
            videoId = videoId,
            videoStatus = video.status,
            pipeline = pipelineDto,
            status = video.status,
            pipelineStatus = pipeline?.status,
            pipelineId = pipeline?.pipelineId,
            playbackUrl = video.playbackUrl,
            posterUrl = video.posterUrl,
            playbackType = video.playbackType,
            durationMs = video.durationMs,
            width = video.width,
            height = video.height,
            mediaSubmittedAt = video.mediaSubmittedAt,
            mediaCompletedAt = video.mediaCompletedAt,
            errorMessage = pipeline?.errorMessage,
        )
    }

    fun previewWorkspace(tutorialId: Long): TutorialWorkspaceResponse {
        val detail = detail(tutorialId)
        val video = detail.primaryVideo ?: throw BusinessException(ApiErrorCodes.RESOURCE_NOT_READY, "primary video not found")
        if (video.status != "READY") throw BusinessException(ApiErrorCodes.RESOURCE_NOT_READY, "primary video must be READY")
        val playbackUrl = video.playbackUrl?.takeIf { it.isNotBlank() }
            ?: throw BusinessException(ApiErrorCodes.RESOURCE_NOT_READY, "primary video playbackUrl is not ready")
        val durationMs = video.durationMs
        val author = dataGateway.query.findUserById(FindUserByIdQuery(detail.authorUserId))
            ?: throw BusinessException(ApiErrorCodes.NOT_FOUND, "author not found")
        val sourceDto = detail.sourceUrl?.let { sourceUrl ->
            val source = detail.source
            if (source == null || source.resourceId == null || source.resourceId <= 0 || source.resourceType != "TUTORIAL_SOURCE" || source.status != "READY") {
                null
            } else {
                val signedSourceUrl = signPrivateReadUrlIfNeeded(sourceUrl) ?: sourceUrl
                WorkspaceSourceDto(
                    resourceId = source.resourceId,
                    url = signedSourceUrl,
                    contentType = source.contentType ?: "text/markdown",
                    sha256 = source.sha256,
                    updatedAt = source.updatedAt ?: detail.updatedAt,
                )
            }
        }
        val signedTracks = detail.tracks.map { it.copy(vttUrl = signPrivateReadUrlIfNeeded(it.vttUrl)) }
        val avatarResource = author.avatarUrl?.let { dataGateway.query.findResourceByUrl(FindResourceByUrlQuery(it)) }
        val playbackResource = dataGateway.query.findResourceByUrl(FindResourceByUrlQuery(playbackUrl))
        return TutorialWorkspaceResponse(
            tutorial = WorkspaceTutorialDto(
                id = detail.id,
                title = detail.title,
                summary = detail.summary,
                cover = detail.coverUrl?.let { ResourceRefDto(detail.cover?.resourceId, it) },
                durationMs = durationMs,
                publishedAt = detail.publishedAt,
                stats = TutorialStatsDto(
                    viewCount = 0,
                    likeCount = 0,
                    commentCount = 0,
                    saveCount = 0,
                ),
                status = detail.status,
                reviewStatus = detail.reviewStatus,
            ),
            author = WorkspaceAuthorDto(
                id = author.userId,
                nickname = author.nickname,
                avatar = author.avatarUrl?.let { ResourceRefDto(avatarResource?.id, it) },
                followerCount = 0,
                followed = false,
            ),
            video = WorkspaceVideoDto(
                id = video.id,
                resourceId = playbackResource?.id,
                status = video.status,
                playbackType = video.playbackType ?: "HLS",
                playbackUrl = playbackUrl,
                posterUrl = video.posterUrl,
                durationMs = durationMs,
                tracks = signedTracks
                    .filter { it.kind == "SUBTITLE" && it.status == "READY" && !it.vttUrl.isNullOrBlank() }
                    .map {
                        WorkspaceTrackDto(
                            label = it.label,
                            srclang = it.language,
                            kind = "subtitles",
                            url = requireNotNull(it.vttUrl),
                            default = it.isDefault,
                        )
                    },
            ),
            source = sourceDto,
            viewerState = WorkspaceViewerStateDto(
                liked = false,
                saved = false,
                lastPositionMs = 0,
                progressPercent = 0.0,
                currentStepIndex = null,
            ),
        )
    }

    private fun mutationOrThrow(
        result: TutorialDraftMutationResult,
        invalidStatusMessage: String = "tutorial status invalid",
    ): com.meow.gateway.transaction.TutorialDraftMutationSnapshot =
        when (result) {
            is TutorialDraftMutationResult.Succeeded -> result.snapshot
            TutorialDraftMutationResult.TutorialNotFound -> throw BusinessException(ApiErrorCodes.NOT_FOUND, "tutorial not found")
            TutorialDraftMutationResult.CommunityNotFound -> throw BusinessException(ApiErrorCodes.NOT_FOUND, "community not found")
            TutorialDraftMutationResult.CommunityInactive -> throw BusinessException(ApiErrorCodes.STATUS_INVALID, "community is not active")
            TutorialDraftMutationResult.Forbidden -> throw BusinessException(ApiErrorCodes.FORBIDDEN, "forbidden")
            TutorialDraftMutationResult.InvalidTutorialStatus -> throw BusinessException(ApiErrorCodes.STATUS_INVALID, invalidStatusMessage)
            TutorialDraftMutationResult.ResourceNotReady -> throw BusinessException(ApiErrorCodes.RESOURCE_NOT_READY, "resource not ready")
        }

    private fun validateTitle(value: String?): String {
        val title = value?.trim() ?: throw invalid("title is required")
        if (title.isBlank() || title.length > MAX_TITLE_LENGTH) throw invalid("title is invalid")
        return title
    }

    private fun validateRequiredSummary(value: String?): String {
        val summary = value?.trim() ?: throw invalid("summary is required")
        if (summary.isBlank() || summary.length > MAX_SUMMARY_LENGTH) throw invalid("summary is invalid")
        return summary
    }

    private fun validateOptionalSummary(value: String): String {
        val summary = value.trim()
        if (summary.isBlank() || summary.length > MAX_SUMMARY_LENGTH) throw invalid("summary is invalid")
        return summary
    }

    private fun validateReason(value: String?): String {
        val reason = value?.trim() ?: throw invalid("reason is required")
        if (reason.isBlank() || reason.length > MAX_REASON_LENGTH) throw invalid("reason is invalid")
        return reason
    }

    private fun invalid(message: String): Nothing = throw BusinessException(ApiErrorCodes.PARAM_INVALID, message)

    private fun currentActor(): Actor {
        val loginUser = SecurityUtil.getCurrentLoginUser()
        return Actor(loginUser.userId, loginUser.authorities.any { it.authority == "ROLE_ADMIN" })
    }

    private fun AuthoringTutorialDetailSnapshot.toResponseStrict(): AuthoringTutorialDetailResponse {
        if (primaryVideo == null) throw BusinessException(ApiErrorCodes.RESOURCE_NOT_READY, "primary video not found")
        if (communityName == null || communitySlug == null) throw BusinessException(ApiErrorCodes.NOT_FOUND, "community not found")
        return toResponse()
    }

    private fun AuthoringTutorialDetailSnapshot.toResponse() = AuthoringTutorialDetailResponse(
        id = id,
        communityId = communityId,
        authorUserId = authorUserId,
        title = title,
        summary = summary,
        status = status,
        reviewStatus = reviewStatus,
        rejectedReason = rejectedReason,
        cover = cover?.toRef(),
        source = source?.toRef(),
        primaryVideo = primaryVideo?.toDto(),
        tracks = tracks.map {
            AuthoringTrack(
                id = it.id,
                videoId = it.videoId,
                language = it.language,
                label = it.label,
                kind = it.kind,
                isDefault = it.isDefault,
                rawUrl = it.rawUrl,
                vttUrl = it.vttUrl,
                status = it.status,
                createdAt = it.createdAt?.toString(),
                updatedAt = it.updatedAt?.toString(),
            )
        },
        createdAt = createdAt?.toString(),
        updatedAt = updatedAt?.toString(),
        coverUrl = coverUrl,
        sourceUrl = sourceUrl,
        publicSourceUrl = publicSourceUrl,
        publishedAt = publishedAt?.toString(),
        deletedAt = deletedAt?.toString(),
        community = if (communityName != null && communitySlug != null) AuthoringCommunityDTO(communityId, communityName, communitySlug) else null,
    )

    private fun AuthoringTutorialDetailSnapshot.toListItemOrNull(): AuthoringTutorialListItemDTO? {
        val video = primaryVideo ?: return null
        val name = communityName ?: return null
        val slug = communitySlug ?: return null
        return AuthoringTutorialListItemDTO(
            id = id,
            title = title,
            summary = summary,
            coverUrl = coverUrl,
            status = status,
            reviewStatus = reviewStatus,
            rejectedReason = rejectedReason,
            publishedAt = publishedAt?.toString(),
            deletedAt = deletedAt?.toString(),
            createdAt = createdAt?.toString(),
            updatedAt = updatedAt?.toString(),
            community = AuthoringCommunityDTO(communityId, name, slug),
            primaryVideo = AuthoringVideoSummaryDTO(video.id, video.status, video.playbackType, video.durationMs, video.playbackUrl, video.posterUrl),
            hasSource = !sourceUrl.isNullOrBlank(),
            hasSubtitle = tracks.any { it.kind == "SUBTITLE" && !it.vttUrl.isNullOrBlank() },
            canEdit = canEnterEditMode(),
            canRestore = false,
        )
    }

    private fun com.meow.gateway.query.AuthoringPrimaryVideoSnapshot.toDto() = AuthoringPrimaryVideo(
        id = id,
        sourceUrl = sourceUrl,
        playbackUrl = playbackUrl,
        posterUrl = posterUrl,
        status = status,
        title = title,
        role = role,
        sortOrder = sortOrder,
        playbackType = playbackType,
        durationMs = durationMs,
        width = width,
        height = height,
        mediaSubmittedAt = mediaSubmittedAt?.toString(),
        mediaCompletedAt = mediaCompletedAt?.toString(),
        createdAt = createdAt?.toString(),
        updatedAt = updatedAt?.toString(),
    )

    private fun ResourceSnapshot.toRef() = AuthoringResourceRef(
        resourceId = id.takeIf { it > 0 },
        url = url,
        resourceType = resourceType,
        status = status,
        contentType = contentType,
        sha256 = sha256,
        updatedAt = updatedAt?.toString(),
    )

    private fun requireVideo(detail: AuthoringTutorialDetailResponse, videoId: Long): AuthoringPrimaryVideo =
        detail.primaryVideo?.takeIf { it.id == videoId } ?: throw BusinessException(ApiErrorCodes.NOT_FOUND, "video not found")

    private fun AuthoringTutorialDetailSnapshot.canEnterEditMode(): Boolean =
        status == "DRAFT" && reviewStatus in EDITABLE_REVIEW_STATUS

    private fun AuthoringTutorialDetailResponse.canEnterEditMode(): Boolean =
        status == "DRAFT" && reviewStatus in EDITABLE_REVIEW_STATUS

    private fun validateSourceContent(value: String?): String {
        val text = value ?: throw invalid("content is required")
        if (text.isBlank() || text.toByteArray(Charsets.UTF_8).size > MAX_SOURCE_BYTES) throw invalid("source content is invalid")
        return text
    }

    private fun validateSourceForSubmit(tutorialId: Long) {
        val detail = detail(tutorialId)
        val sourceUrl = detail.sourceUrl?.takeIf { it.isNotBlank() }
            ?: throw BusinessException(ApiErrorCodes.PARAM_INVALID, "source is required")
        if (detail.source?.status != "READY") {
            throw BusinessException(ApiErrorCodes.RESOURCE_NOT_READY, "source is not ready")
        }
        val video = detail.primaryVideo ?: throw BusinessException(ApiErrorCodes.RESOURCE_NOT_READY, "primary video not found")
        if (video.status != "READY") throw BusinessException(ApiErrorCodes.RESOURCE_NOT_READY, "primary video must be READY")
        if (video.playbackUrl.isNullOrBlank()) throw BusinessException(ApiErrorCodes.RESOURCE_NOT_READY, "primary video playbackUrl is not ready")
        if (video.durationMs == null) throw BusinessException(ApiErrorCodes.RESOURCE_NOT_READY, "primary video duration is not ready")
        if (detail.hasInvalidSubtitleTrack()) {
            throw BusinessException(ApiErrorCodes.RESOURCE_NOT_READY, "subtitle invalid")
        }
        val text = storageObjectClient.readText(sourceUrl, MAX_SOURCE_BYTES)
        val result = validateMarkdown(text, detail.validationContext(enforceReadyVideo = true))
        if (result.errors.isNotEmpty()) {
            val videoNotReady = result.errors.any { it.code == "VIDEO_NOT_READY" }
            val code = if (videoNotReady) ApiErrorCodes.RESOURCE_NOT_READY else ApiErrorCodes.PARAM_INVALID
            throw BusinessException(code, result.errors.first().message)
        }
    }

    private fun AuthoringTutorialDetailResponse.hasInvalidSubtitleTrack(): Boolean =
        tracks.any { it.kind == "SUBTITLE" && (it.rawUrl != null || it.vttUrl != null) && it.status != "READY" }

    private fun AuthoringTutorialDetailResponse.validationContext(enforceReadyVideo: Boolean) =
        ValidationContext(
            durationMs = primaryVideo?.durationMs,
            videoStatus = primaryVideo?.status,
            enforceReadyVideo = enforceReadyVideo,
            coverUploaded = !coverUrl.isNullOrBlank(),
            hasReadyVttSubtitle = tracks.any { it.kind == "SUBTITLE" && it.status == "READY" && !it.vttUrl.isNullOrBlank() },
        )

    private fun validateMarkdown(text: String, context: ValidationContext): SourceValidationResultDTO {
        val errors = mutableListOf<ValidationIssueDTO>()
        val hints = mutableListOf<ValidationIssueDTO>()
        if (text.isBlank()) {
            errors += ValidationIssueDTO("SOURCE_EMPTY", "Markdown 内容为空，请先保存一份文本草稿。", severity = "ERROR", suggestion = "请先保存一份 Markdown 草稿。")
        }
        val lines = text.lines()
        val headings = collectStepHeadings(lines)
        val stepCount = headings.size
        if (stepCount == 0) {
            errors += ValidationIssueDTO("STEP_REQUIRED", "未检测到任何步骤标题。请至少添加一个 `## 第一步`。", severity = "ERROR", suggestion = "请至少添加一个 `## 第一步`。")
        }
        var coverage: Long? = null
        val metadata = parseMetadataBlocks(lines, headings, context.durationMs)
        errors += metadata.errors
        hints += metadata.hints
        errors += validateStepTimeline(lines, headings)
        coverage = addCoverage(coverage, metadata.coverageMs)
        val timestamp = Regex("""\[(\d{1,2}):(\d{2})(?::(\d{2}))?\s*-\s*(\d{1,2}):(\d{2})(?::(\d{2}))?]""")
        lines.forEachIndexed { index, line ->
            if (isMalformedTimestampLine(line, timestamp)) {
                errors += ValidationIssueDTO("TIMESTAMP_FORMAT_INVALID", "timestamp format is invalid", index + 1, "ERROR")
            }
            timestamp.findAll(line).forEach { match ->
                val start = parseTimestamp(match.groupValues[1], match.groupValues[2], match.groupValues[3])
                val end = parseTimestamp(match.groupValues[4], match.groupValues[5], match.groupValues[6])
                if (end < start) {
                    errors += ValidationIssueDTO(
                        "STEP_TIME_REVERSED",
                        "第 ${index + 1} 行的时间戳不合法：结束时间 ${formatTimestamp(end)} 早于开始时间 ${formatTimestamp(start)}。请将结束时间调整为大于或等于开始时间。",
                        index + 1,
                        "ERROR",
                        suggestion = "请将结束时间调整为大于或等于开始时间。",
                    )
                }
                context.durationMs?.let {
                    if (start > it || end > it) {
                        errors += ValidationIssueDTO(
                            "STEP_TIME_EXCEEDS_VIDEO_DURATION",
                            "第 ${index + 1} 行的时间戳超过视频总时长 ${formatTimestamp(it)}。请将该步骤时间调整到视频时长范围内。",
                            index + 1,
                            "ERROR",
                            suggestion = "请将该步骤时间调整到视频时长范围内。",
                        )
                    }
                }
                coverage = addCoverage(coverage, (end - start).coerceAtLeast(0))
            }
        }
        if (context.enforceReadyVideo && context.videoStatus != "READY") {
            errors += ValidationIssueDTO("VIDEO_NOT_READY", "primary video must be READY", severity = "ERROR")
        } else if (!context.enforceReadyVideo && context.videoStatus != "READY") {
            hints += ValidationIssueDTO("VIDEO_NOT_READY", "video is not ready", severity = "WARNING")
        }
        if (!context.coverUploaded) hints += ValidationIssueDTO("COVER_NOT_UPLOADED", "cover is not uploaded", severity = "WARNING")
        if (!context.hasReadyVttSubtitle) hints += ValidationIssueDTO("SUBTITLE_NOT_UPLOADED", "subtitle VTT is not uploaded", severity = "WARNING")
        return SourceValidationResultDTO(errors.isEmpty(), errors, hints, hints, stepCount, coverage)
    }

    private fun collectStepHeadings(lines: List<String>): List<StepHeading> =
        lines.mapIndexedNotNull { index, line ->
            val trimmed = line.trimStart()
            if (trimmed.startsWith("##")) StepHeading(index = index, title = trimmed.removePrefix("##").trim().takeIf { it.isNotBlank() }) else null
        }.mapIndexed { stepIndex, heading -> heading.copy(stepIndex = stepIndex) }

    private fun parseMetadataBlocks(lines: List<String>, headings: List<StepHeading>, durationMs: Long?): ParsedMetadataValidation {
        val errors = mutableListOf<ValidationIssueDTO>()
        val hints = mutableListOf<ValidationIssueDTO>()
        var coverage: Long? = null
        var index = 0
        while (index < lines.size) {
            if (lines[index].trim() != "---") {
                index++
                continue
            }
            val end = ((index + 1) until lines.size).firstOrNull { lines[it].trim() == "---" }
            if (end == null) {
                index++
                continue
            }
            val step = findNextStepAfter(headings, end)
            var hasBrief = false
            for (lineIndex in (index + 1) until end) {
                val line = lines[lineIndex].trim()
                if (line.startsWith(">-") && line.endsWith("<-")) {
                    val brief = line.removePrefix(">-").removeSuffix("<-").trim()
                    if (brief.isNotBlank()) hasBrief = true
                    continue
                }
                if (!isMetadataTimestampCandidate(line)) continue
                val parsed = parseFlexibleTimestamp(line)
                if (parsed == null) {
                    errors += ValidationIssueDTO(
                        "STEP_TIME_FORMAT_INVALID",
                        "${formatStepPrefix(step)}时间戳格式无法解析：`${line}`。请使用 `HH:mm:ss.SSS - HH:mm:ss.SSS` 格式。",
                        lineIndex + 1,
                        "ERROR",
                        step?.stepIndex,
                        step?.title,
                        "请使用 `HH:mm:ss.SSS - HH:mm:ss.SSS` 格式。",
                    )
                    continue
                }
                val (start, finish) = parsed
                if (finish < start) {
                    errors += ValidationIssueDTO(
                        "STEP_TIME_REVERSED",
                        "${formatStepPrefix(step)}时间戳不合法：结束时间 ${formatTimestamp(finish)} 早于开始时间 ${formatTimestamp(start)}。请将结束时间调整为大于或等于开始时间。",
                        lineIndex + 1,
                        "ERROR",
                        step?.stepIndex,
                        step?.title,
                        "请将结束时间调整为大于或等于开始时间。",
                    )
                }
                durationMs?.let {
                    if (start > it || finish > it) {
                        errors += ValidationIssueDTO(
                            "STEP_TIME_EXCEEDS_VIDEO_DURATION",
                            "${formatStepPrefix(step)}结束时间 ${formatTimestamp(finish)} 超过视频总时长 ${formatTimestamp(it)}。请将该步骤时间调整到视频时长范围内。",
                            lineIndex + 1,
                            "ERROR",
                            step?.stepIndex,
                            step?.title,
                            "请将该步骤时间调整到视频时长范围内。",
                        )
                    }
                }
                coverage = addCoverage(coverage, (finish - start).coerceAtLeast(0))
            }
            if (!hasBrief) {
                hints += ValidationIssueDTO("STEP_BRIEF_EMPTY", "step brief is empty", end + 1, "WARNING", step?.stepIndex, step?.title)
            }
            index = end + 1
        }
        return ParsedMetadataValidation(errors, hints, coverage)
    }

    private fun validateStepTimeline(lines: List<String>, headings: List<StepHeading>): List<ValidationIssueDTO> {
        val errors = mutableListOf<ValidationIssueDTO>()
        var previous: StepTimestampRange? = null
        headings.forEach { heading ->
            val range = timestampRangeForStep(lines, headings, heading) ?: return@forEach
            if (range.end < range.start) return@forEach
            val previousRange = previous
            if (previousRange != null && range.start < previousRange.end) {
                errors += ValidationIssueDTO(
                    "STEP_TIME_OVERLAP",
                    "第 ${heading.stepIndex + 1} 步《${heading.title ?: "未命名步骤"}》的开始时间 ${formatTimestamp(range.start)} 早于第 ${previousRange.stepIndex + 1} 步《${previousRange.title ?: "未命名步骤"}》的结束时间 ${formatTimestamp(previousRange.end)}，两个步骤时间范围发生重叠。",
                    range.line,
                    "ERROR",
                    heading.stepIndex,
                    heading.title,
                    "请调整当前步骤开始时间，或缩短上一个步骤结束时间。",
                )
            }
            previous = range
        }
        return errors
    }

    private fun timestampRangeForStep(lines: List<String>, headings: List<StepHeading>, heading: StepHeading): StepTimestampRange? {
        val block = findMetadataBlockBefore(lines, heading.index) ?: return null
        val timestampLine = block.lines.firstOrNull { isMetadataTimestampCandidate(it.value.trim()) } ?: return null
        val parsed = parseFlexibleTimestamp(timestampLine.value.trim()) ?: return null
        return StepTimestampRange(heading.stepIndex, heading.title, parsed.first, parsed.second, timestampLine.index + 1)
    }

    private fun findMetadataBlockBefore(lines: List<String>, headingLineIndex: Int): MetadataBlock? {
        val end = (headingLineIndex - 1 downTo 0).firstOrNull { lines[it].trim() == "---" } ?: return null
        val start = (end - 1 downTo 0).firstOrNull { lines[it].trim() == "---" } ?: return null
        return MetadataBlock(lines.subList(start + 1, end).mapIndexed { offset, value -> IndexedLine(start + 1 + offset, value) })
    }

    private fun findNextStepAfter(headings: List<StepHeading>, blockEndIndex: Int): StepHeading? =
        headings.firstOrNull { it.index > blockEndIndex }

    private fun isMetadataTimestampCandidate(line: String): Boolean {
        if (line.isBlank() || line.startsWith(">-")) return false
        return "-" in line && ":" in line && line.any { it.isDigit() }
    }

    private fun parseFlexibleTimestamp(line: String): Pair<Long, Long>? {
        val match = METADATA_TIMESTAMP.matchEntire(line.trim()) ?: return null
        val start = parseFlexibleTimestampPart(match.groupValues[1]) ?: return null
        val end = parseFlexibleTimestampPart(match.groupValues[2]) ?: return null
        return start to end
    }

    private fun parseFlexibleTimestampPart(value: String): Long? {
        val parts = value.trim().split(":")
        if (parts.size !in 2..3) return null
        val secondsPart = parts.last()
        val secondsPieces = secondsPart.split(".")
        if (secondsPieces.size > 2) return null
        val seconds = secondsPieces[0].toLongOrNull() ?: return null
        val millis = secondsPieces.getOrNull(1)?.let {
            if (it.length !in 1..3 || it.any { char -> !char.isDigit() }) return null
            it.padEnd(3, '0').toLong()
        } ?: 0L
        if (seconds !in 0..59 || millis !in 0..999) return null
        return if (parts.size == 2) {
            val minutes = parts[0].toLongOrNull() ?: return null
            (minutes * 60 + seconds) * 1000 + millis
        } else {
            val hours = parts[0].toLongOrNull() ?: return null
            val minutes = parts[1].toLongOrNull() ?: return null
            if (minutes !in 0..59) return null
            (hours * 3600 + minutes * 60 + seconds) * 1000 + millis
        }
    }

    private fun addCoverage(current: Long?, value: Long?): Long? =
        value?.let { (current ?: 0L) + it } ?: current

    private fun isMalformedTimestampLine(line: String, timestamp: Regex): Boolean {
        val trimmed = line.trimStart()
        if (!trimmed.startsWith("[")) return false
        val close = trimmed.indexOf(']')
        if (close <= 1) return false
        val bracketed = trimmed.substring(0, close + 1)
        val content = bracketed.substring(1, bracketed.length - 1)
        return "-" in content && (content.any { it.isDigit() } || ":" in content) && !timestamp.matches(bracketed)
    }

    private fun parseTimestamp(a: String, b: String, c: String): Long {
        val first = a.toLongOrNull() ?: throw invalid("timestamp is invalid")
        val second = b.toLongOrNull() ?: throw invalid("timestamp is invalid")
        val third = c.takeIf { it.isNotBlank() }?.toLongOrNull()
        if (second !in 0..59 || (third != null && third !in 0..59)) throw invalid("timestamp is invalid")
        val totalSeconds = if (third == null) first * 60 + second else first * 3600 + second * 60 + third
        return totalSeconds * 1000
    }

    private fun formatStepPrefix(step: StepHeading?): String =
        step?.let { "第 ${it.stepIndex + 1} 步《${it.title ?: "未命名步骤"}》的" } ?: ""

    private fun formatTimestamp(ms: Long): String {
        val hours = ms / 3_600_000
        val minutes = (ms % 3_600_000) / 60_000
        val seconds = (ms % 60_000) / 1000
        val millis = ms % 1000
        return "%02d:%02d:%02d.%03d".format(hours, minutes, seconds, millis)
    }

    private fun fallbackTranscode(tutorialId: Long, videoId: Long, sourceUrl: String, actorUserId: Long) {
        val pipelineId = "creator-$videoId-${System.currentTimeMillis()}"
        val prefix = "/file/public/videos/$videoId/"
        val create = dataGateway.transaction.createMediaPipeline(
            CreateMediaPipelineCommand(pipelineId, tutorialId, videoId, sourceUrl, prefix, actorUserId, null)
        )
        when (create) {
            CreateMediaPipelineResult.Created -> Unit
            CreateMediaPipelineResult.ActivePipelineExists -> throw BusinessException(ApiErrorCodes.RESOURCE_PROCESSING, "active media pipeline exists")
            CreateMediaPipelineResult.VideoNotFound -> throw BusinessException(ApiErrorCodes.NOT_FOUND, "video not found")
            CreateMediaPipelineResult.InvalidVideoState -> throw BusinessException(ApiErrorCodes.STATUS_INVALID, "video status invalid")
            CreateMediaPipelineResult.AlreadyExists -> throw BusinessException(ApiErrorCodes.RESOURCE_PROCESSING, "media pipeline already exists")
        }
        dataGateway.transaction.markMediaPipelineQueued(MarkMediaPipelineQueuedCommand(pipelineId))
        val reason = "media disabled cannot determine video duration"
        dataGateway.transaction.markMediaPipelineFailed(MarkMediaPipelineFailedCommand(pipelineId, reason))
        dataGateway.transaction.markVideoMediaFailed(MarkVideoMediaFailedCommand(videoId, reason))
        throw BusinessException(ApiErrorCodes.RESOURCE_PROCESSING, reason)
    }

    private fun latestKnownPipeline(videoId: Long) =
        dataGateway.query.findLatestMediaPipelineByVideo(FindLatestMediaPipelineByVideoQuery(videoId))

    private fun sha256(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }

    private fun signPrivateReadUrlIfNeeded(url: String?): String? {
        if (url == null || !url.startsWith("/file/private/")) return url
        val (bucket, key) = parseFileUrl(url)
        val (signature, expiresAt) = privateReadUrlSigner.createSignature(bucket, key, null)
        return "$url?expires=$expiresAt&sign=$signature"
    }

    private fun parseFileUrl(url: String): Pair<String, String> {
        val rest = url.removePrefix("/file/")
        return rest.substringBefore('/') to rest.substringAfter('/')
    }

    private fun readSourceTextOrNotReady(sourceUrl: String): String =
        try {
            storageObjectClient.readText(sourceUrl, MAX_SOURCE_BYTES)
        } catch (ex: BusinessException) {
            throw BusinessException(ApiErrorCodes.RESOURCE_NOT_READY, ex.message ?: "source object is not ready")
        }

    private fun AuthoringTutorialDetailResponse.toReviewStateResponse() =
        SubmitReviewResponse(
            id = id,
            tutorialId = id,
            status = status,
            reviewStatus = reviewStatus,
            rejectedReason = rejectedReason,
            updatedAt = updatedAt,
            publishedAt = publishedAt,
            deletedAt = deletedAt,
        )

    private fun com.meow.gateway.transaction.TutorialDraftMutationSnapshot.toReviewStateResponse() =
        SubmitReviewResponse(
            id = tutorialId,
            tutorialId = tutorialId,
            status = status,
            reviewStatus = reviewStatus,
            updatedAt = null,
            publishedAt = publishedAt?.toString(),
            deletedAt = deletedAt?.toString(),
            canRestore = status == "DELETED" && reviewStatus == "APPROVED" && deletedAt != null,
        )

    private data class Actor(val userId: Long, val isAdmin: Boolean)
    private data class ValidationContext(
        val durationMs: Long?,
        val videoStatus: String?,
        val enforceReadyVideo: Boolean,
        val coverUploaded: Boolean,
        val hasReadyVttSubtitle: Boolean,
    )
    private data class StepHeading(val index: Int, val title: String?, val stepIndex: Int = 0)
    private data class ParsedMetadataValidation(
        val errors: List<ValidationIssueDTO>,
        val hints: List<ValidationIssueDTO>,
        val coverageMs: Long?,
    )

    private data class IndexedLine(val index: Int, val value: String)

    private data class MetadataBlock(val lines: List<IndexedLine>)

    private data class StepTimestampRange(val stepIndex: Int, val title: String?, val start: Long, val end: Long, val line: Int)

    private companion object {
        const val MAX_TITLE_LENGTH = 255
        const val MAX_SUMMARY_LENGTH = 2000
        const val MAX_REASON_LENGTH = 1000
        val TUTORIAL_STATUSES = setOf("DRAFT", "PUBLISHED", "ARCHIVED", "DELETED")
        val REVIEW_STATUSES = setOf("DRAFT", "PENDING_REVIEW", "APPROVED", "REJECTED", "WITHDRAWN")
        const val MAX_SOURCE_BYTES = 1024 * 1024L
        val EDITABLE_REVIEW_STATUS = setOf("DRAFT", "WITHDRAWN")
        val SORTS = setOf("UPDATED_DESC", "CREATED_DESC", "PUBLISHED_DESC")
        val METADATA_TIMESTAMP = Regex("""\s*(\d{1,2}:\d{2}(?::\d{2})?(?:\.\d{1,3})?)\s*-\s*(\d{1,2}:\d{2}(?::\d{2})?(?:\.\d{1,3})?)\s*""")
    }
}
