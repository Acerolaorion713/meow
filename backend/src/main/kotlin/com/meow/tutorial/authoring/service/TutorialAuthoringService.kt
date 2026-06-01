package com.meow.tutorial.authoring.service

import com.meow.common.exception.ApiErrorCodes
import com.meow.common.exception.BusinessException
import com.meow.common.util.SecurityUtil
import com.meow.gateway.DataGateway
import com.meow.gateway.query.AuthoringTutorialDetailSnapshot
import com.meow.gateway.query.FindAuthoringTutorialDetailQuery
import com.meow.gateway.query.FindAuthoringTutorialDetailResult
import com.meow.gateway.query.FindUserByIdQuery
import com.meow.gateway.query.FindLatestMediaPipelineByVideoQuery
import com.meow.gateway.query.ListMyTutorialsQuery
import com.meow.gateway.query.ResourceSnapshot
import com.meow.gateway.query.findAuthoringTutorialDetail
import com.meow.gateway.query.findUserById
import com.meow.gateway.query.findLatestMediaPipelineByVideo
import com.meow.gateway.query.listMyTutorials
import com.meow.gateway.transaction.CompleteMediaPipelineCommand
import com.meow.gateway.transaction.CompleteMediaPipelineResult
import com.meow.gateway.transaction.CompleteMediaTrackOutput
import com.meow.gateway.transaction.CreateMediaPipelineCommand
import com.meow.gateway.transaction.CreateMediaPipelineResult
import com.meow.gateway.transaction.CreateTutorialDraftCommand
import com.meow.gateway.transaction.DeleteTutorialDraftCommand
import com.meow.gateway.transaction.MarkMediaPipelineQueuedCommand
import com.meow.gateway.transaction.RejectTutorialReviewCommand
import com.meow.gateway.transaction.SubmitTutorialReviewCommand
import com.meow.gateway.transaction.TutorialDraftMutationResult
import com.meow.gateway.transaction.UpdateTutorialDraftCommand
import com.meow.gateway.transaction.UpsertMediaOutputResourceCommand
import com.meow.gateway.transaction.UpsertTutorialSourceCommand
import com.meow.gateway.transaction.WithdrawTutorialReviewCommand
import com.meow.gateway.transaction.completeMediaPipeline
import com.meow.gateway.transaction.createMediaPipeline
import com.meow.gateway.transaction.createTutorialDraft
import com.meow.gateway.transaction.deleteTutorialDraft
import com.meow.gateway.transaction.markMediaPipelineQueued
import com.meow.gateway.transaction.rejectTutorialReview
import com.meow.gateway.transaction.submitTutorialReview
import com.meow.gateway.transaction.updateTutorialDraft
import com.meow.gateway.transaction.upsertTutorialSource
import com.meow.gateway.transaction.withdrawTutorialReview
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
import com.meow.tutorial.authoring.dto.PreviewAuthorDTO
import com.meow.tutorial.authoring.dto.PreviewSourceDTO
import com.meow.tutorial.authoring.dto.PreviewTutorialDTO
import com.meow.tutorial.authoring.dto.PreviewTutorialStatsDTO
import com.meow.tutorial.authoring.dto.PreviewTrackDTO
import com.meow.tutorial.authoring.dto.PreviewVideoDTO
import com.meow.tutorial.authoring.dto.PreviewViewerStateDTO
import com.meow.tutorial.authoring.dto.PreviewWorkspaceDTO
import com.meow.tutorial.authoring.dto.RejectTutorialReviewRequest
import com.meow.tutorial.authoring.dto.SourceResponse
import com.meow.tutorial.authoring.dto.SourceValidationResultDTO
import com.meow.tutorial.authoring.dto.SubmitReviewResponse
import com.meow.tutorial.authoring.dto.TranscodeStatusDTO
import com.meow.tutorial.authoring.dto.UpdateTutorialDraftRequest
import com.meow.tutorial.authoring.dto.ValidationIssueDTO
import com.meow.resource.service.StorageObjectClient
import java.security.MessageDigest
import org.springframework.stereotype.Service

@Service
class TutorialAuthoringService(
    private val dataGateway: DataGateway,
    private val storageObjectClient: StorageObjectClient,
    private val mediaOrchestrationService: MediaOrchestrationService,
    private val mediaProperties: MediaProperties,
    private val privateReadUrlSigner: PrivateReadUrlSigner,
) {
    fun createDraft(request: CreateTutorialDraftRequest): AuthoringTutorialDetailResponse {
        val actor = currentActor()
        val communityId = request.communityId ?: throw invalid("communityId is required")
        val title = validateTitle(request.title)
        val summary = validateSummary(request.summary)
        val result = dataGateway.transaction.createTutorialDraft(
            CreateTutorialDraftCommand(actor.userId, actor.isAdmin, communityId, title, summary)
        )
        val snapshot = mutationOrThrow(result)
        return detail(snapshot.tutorialId)
    }

    fun updateDraft(tutorialId: Long, request: UpdateTutorialDraftRequest): AuthoringTutorialDetailResponse {
        val actor = currentActor()
        request.communityId?.let { if (it <= 0) throw invalid("communityId is invalid") }
        val title = request.title?.let { validateTitle(it) }
        val summary = if (request.summary != null) validateSummary(request.summary) else null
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
        val normalizedStatus = status?.takeIf { it.isNotBlank() }?.also { if (it !in TUTORIAL_STATUSES) throw invalid("status is invalid") }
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
            items = result.items.map { it.toListItem() },
            page = result.page,
            size = result.size,
            total = result.total,
            hasNext = result.page.toLong() * result.size < result.total,
        )
    }

    fun detail(tutorialId: Long): AuthoringTutorialDetailResponse {
        val actor = currentActor()
        return when (val result = dataGateway.query.findAuthoringTutorialDetail(FindAuthoringTutorialDetailQuery(tutorialId, actor.userId, actor.isAdmin))) {
            is FindAuthoringTutorialDetailResult.Found -> result.detail.toResponse()
            FindAuthoringTutorialDetailResult.NotFound -> throw BusinessException(ApiErrorCodes.NOT_FOUND, "tutorial not found")
            FindAuthoringTutorialDetailResult.Forbidden -> throw BusinessException(ApiErrorCodes.FORBIDDEN, "forbidden")
        }
    }

    fun submitReview(tutorialId: Long): SubmitReviewResponse {
        val actor = currentActor()
        validateSourceForSubmit(tutorialId)
        mutationOrThrow(dataGateway.transaction.submitTutorialReview(SubmitTutorialReviewCommand(tutorialId, actor.userId, actor.isAdmin)))
        return detail(tutorialId).toReviewStateResponse()
    }

    fun withdrawReview(tutorialId: Long): SubmitReviewResponse {
        val actor = currentActor()
        mutationOrThrow(dataGateway.transaction.withdrawTutorialReview(WithdrawTutorialReviewCommand(tutorialId, actor.userId, actor.isAdmin)))
        return detail(tutorialId).toReviewStateResponse()
    }

    fun rejectReview(tutorialId: Long, request: RejectTutorialReviewRequest): SubmitReviewResponse {
        val actor = currentActor()
        val reason = validateReason(request.reason)
        mutationOrThrow(dataGateway.transaction.rejectTutorialReview(RejectTutorialReviewCommand(tutorialId, actor.userId, actor.isAdmin, reason)))
        return detail(tutorialId).toReviewStateResponse()
    }

    fun deleteDraft(tutorialId: Long) {
        val actor = currentActor()
        mutationOrThrow(dataGateway.transaction.deleteTutorialDraft(DeleteTutorialDraftCommand(tutorialId, actor.userId, actor.isAdmin)))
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
        val actor = currentActor()
        val text = validateSourceContent(content)
        val detail = when (val result = dataGateway.query.findAuthoringTutorialDetail(FindAuthoringTutorialDetailQuery(tutorialId, actor.userId, actor.isAdmin))) {
            is FindAuthoringTutorialDetailResult.Found -> result.detail
            FindAuthoringTutorialDetailResult.NotFound -> throw BusinessException(ApiErrorCodes.NOT_FOUND, "tutorial not found")
            FindAuthoringTutorialDetailResult.Forbidden -> throw BusinessException(ApiErrorCodes.FORBIDDEN, "forbidden")
        }
        if (detail.status != "DRAFT" || detail.reviewStatus !in EDITABLE_REVIEW_STATUS) {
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
        return validateMarkdown(text, detail.primaryVideo?.durationMs, detail.primaryVideo?.status, enforceReadyVideo = false)
    }

    fun transcode(tutorialId: Long, videoId: Long): TranscodeStatusDTO {
        val actor = currentActor()
        val detail = detail(tutorialId)
        val video = requireVideo(detail, videoId)
        if (detail.status != "DRAFT" || detail.reviewStatus !in EDITABLE_REVIEW_STATUS) {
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

    fun previewWorkspace(tutorialId: Long): PreviewWorkspaceDTO {
        val detail = detail(tutorialId)
        val video = detail.primaryVideo ?: throw BusinessException(ApiErrorCodes.RESOURCE_NOT_READY, "primary video not found")
        if (video.status != "READY") throw BusinessException(ApiErrorCodes.RESOURCE_NOT_READY, "primary video must be READY")
        val author = dataGateway.query.findUserById(FindUserByIdQuery(detail.authorUserId))
            ?: throw BusinessException(ApiErrorCodes.NOT_FOUND, "author not found")
        val sourceUrl = detail.sourceUrl ?: throw BusinessException(ApiErrorCodes.RESOURCE_NOT_READY, "source not found")
        val signedSourceUrl = signPrivateReadUrlIfNeeded(sourceUrl) ?: sourceUrl
        val signedTracks = detail.tracks.map { it.copy(vttUrl = signPrivateReadUrlIfNeeded(it.vttUrl)) }
        return PreviewWorkspaceDTO(
            tutorial = PreviewTutorialDTO(
                id = detail.id,
                title = detail.title,
                summary = detail.summary,
                coverUrl = detail.coverUrl,
                status = detail.status,
                reviewStatus = detail.reviewStatus,
                stats = PreviewTutorialStatsDTO(),
            ),
            author = PreviewAuthorDTO(
                id = author.userId,
                nickname = author.nickname,
                avatarUrl = author.avatarUrl,
            ),
            video = PreviewVideoDTO(
                id = video.id,
                playbackType = video.playbackType,
                playbackUrl = video.playbackUrl,
                posterUrl = video.posterUrl,
                durationMs = video.durationMs,
                status = video.status,
                tracks = signedTracks
                    .filter { it.kind == "SUBTITLE" && !it.vttUrl.isNullOrBlank() }
                    .map {
                        PreviewTrackDTO(
                            label = it.label,
                            srclang = it.language,
                            url = it.vttUrl,
                            default = it.isDefault,
                        )
                    },
            ),
            source = PreviewSourceDTO(
                url = signedSourceUrl,
                contentType = detail.source?.contentType ?: "text/markdown",
                updatedAt = detail.source?.updatedAt ?: detail.updatedAt,
            ),
            viewerState = PreviewViewerStateDTO(),
            tracks = signedTracks,
        )
    }

    private fun mutationOrThrow(result: TutorialDraftMutationResult): com.meow.gateway.transaction.TutorialDraftMutationSnapshot =
        when (result) {
            is TutorialDraftMutationResult.Succeeded -> result.snapshot
            TutorialDraftMutationResult.TutorialNotFound -> throw BusinessException(ApiErrorCodes.NOT_FOUND, "tutorial not found")
            TutorialDraftMutationResult.CommunityNotFound -> throw BusinessException(ApiErrorCodes.NOT_FOUND, "community not found")
            TutorialDraftMutationResult.CommunityInactive -> throw BusinessException(ApiErrorCodes.STATUS_INVALID, "community is not active")
            TutorialDraftMutationResult.Forbidden -> throw BusinessException(ApiErrorCodes.FORBIDDEN, "forbidden")
            TutorialDraftMutationResult.InvalidTutorialStatus -> throw BusinessException(ApiErrorCodes.STATUS_INVALID, "tutorial status invalid")
            TutorialDraftMutationResult.ResourceNotReady -> throw BusinessException(ApiErrorCodes.RESOURCE_NOT_READY, "resource not ready")
        }

    private fun validateTitle(value: String?): String {
        val title = value?.trim() ?: throw invalid("title is required")
        if (title.isBlank() || title.length > MAX_TITLE_LENGTH) throw invalid("title is invalid")
        return title
    }

    private fun validateSummary(value: String?): String? {
        val summary = value?.trim()
        if (summary != null && summary.length > MAX_SUMMARY_LENGTH) throw invalid("summary is invalid")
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
        community = if (communityName != null && communitySlug != null) AuthoringCommunityDTO(communityId, communityName, communitySlug) else null,
    )

    private fun AuthoringTutorialDetailSnapshot.toListItem() = AuthoringTutorialListItemDTO(
        id = id,
        title = title,
        summary = summary,
        coverUrl = coverUrl,
        status = status,
        reviewStatus = reviewStatus,
        rejectedReason = rejectedReason,
        publishedAt = publishedAt?.toString(),
        createdAt = createdAt?.toString(),
        updatedAt = updatedAt?.toString(),
        community = if (communityName != null && communitySlug != null) AuthoringCommunityDTO(communityId, communityName, communitySlug) else null,
        primaryVideo = primaryVideo?.let { AuthoringVideoSummaryDTO(it.id, it.status, it.playbackType, it.durationMs) },
        hasSource = !sourceUrl.isNullOrBlank(),
        hasSubtitle = tracks.any { it.kind == "SUBTITLE" && !it.vttUrl.isNullOrBlank() },
    )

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
        status = status,
        contentType = contentType,
        sha256 = sha256,
        updatedAt = updatedAt?.toString(),
    )

    private fun requireVideo(detail: AuthoringTutorialDetailResponse, videoId: Long): AuthoringPrimaryVideo =
        detail.primaryVideo?.takeIf { it.id == videoId } ?: throw BusinessException(ApiErrorCodes.NOT_FOUND, "video not found")

    private fun validateSourceContent(value: String?): String {
        val text = value ?: throw invalid("content is required")
        if (text.isBlank() || text.toByteArray(Charsets.UTF_8).size > MAX_SOURCE_BYTES) throw invalid("source content is invalid")
        return text
    }

    private fun validateSourceForSubmit(tutorialId: Long) {
        val detail = detail(tutorialId)
        val sourceUrl = detail.sourceUrl ?: throw BusinessException(ApiErrorCodes.UPLOAD_NOT_COMPLETED, "source upload not completed")
        val text = storageObjectClient.readText(sourceUrl, MAX_SOURCE_BYTES)
        val result = validateMarkdown(text, detail.primaryVideo?.durationMs, detail.primaryVideo?.status, enforceReadyVideo = true)
        if (result.errors.isNotEmpty()) {
            val videoNotReady = result.errors.any { it.code == "VIDEO_NOT_READY" }
            val code = if (videoNotReady) ApiErrorCodes.RESOURCE_NOT_READY else ApiErrorCodes.PARAM_INVALID
            throw BusinessException(code, result.errors.first().message)
        }
    }

    private fun validateMarkdown(text: String, durationMs: Long?, videoStatus: String?, enforceReadyVideo: Boolean): SourceValidationResultDTO {
        val errors = mutableListOf<ValidationIssueDTO>()
        val warnings = mutableListOf<ValidationIssueDTO>()
        if (text.isBlank()) errors += ValidationIssueDTO("SOURCE_EMPTY", "content must not be empty", severity = "ERROR")
        val lines = text.lines()
        val stepCount = lines.count { it.trimStart().startsWith("##") }
        if (stepCount == 0) errors += ValidationIssueDTO("STEP_REQUIRED", "at least one step heading is required", severity = "ERROR")
        var coverage: Long? = null
        val timestamp = Regex("""\[(\d{1,2}):(\d{2})(?::(\d{2}))?\s*-\s*(\d{1,2}):(\d{2})(?::(\d{2}))?]""")
        lines.forEachIndexed { index, line ->
            if (isMalformedTimestampLine(line, timestamp)) {
                errors += ValidationIssueDTO("TIMESTAMP_FORMAT_INVALID", "timestamp format is invalid", index + 1, "ERROR")
            }
            timestamp.findAll(line).forEach { match ->
                val start = parseTimestamp(match.groupValues[1], match.groupValues[2], match.groupValues[3])
                val end = parseTimestamp(match.groupValues[4], match.groupValues[5], match.groupValues[6])
                if (end <= start) {
                    errors += ValidationIssueDTO("TIMESTAMP_RANGE_INVALID", "timestamp end must be greater than start", index + 1, "ERROR")
                }
                durationMs?.let {
                    if (start > it || end > it) errors += ValidationIssueDTO("TIMESTAMP_EXCEEDS_DURATION", "timestamp exceeds video duration", index + 1, "ERROR")
                }
                coverage = (coverage ?: 0L) + (end - start).coerceAtLeast(0)
            }
        }
        if (enforceReadyVideo && videoStatus != "READY") {
            errors += ValidationIssueDTO("VIDEO_NOT_READY", "primary video must be READY", severity = "ERROR")
        } else if (!enforceReadyVideo && videoStatus != "READY") {
            warnings += ValidationIssueDTO("VIDEO_NOT_READY", "video is not ready", severity = "WARNING")
        }
        return SourceValidationResultDTO(errors.isEmpty(), errors, warnings, warnings, stepCount, coverage)
    }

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
        val playbackUrl = "${prefix}hls/master.m3u8"
        val posterUrl = "${prefix}poster/cover.jpg"
        val completed = dataGateway.transaction.completeMediaPipeline(
            CompleteMediaPipelineCommand(
                pipelineId = pipelineId,
                videoId = videoId,
                playbackUrl = playbackUrl,
                posterUrl = posterUrl,
                tracks = emptyList<CompleteMediaTrackOutput>(),
                outputResources = listOf(
                    UpsertMediaOutputResourceCommand(playbackUrl, "HLS_PLAYLIST", ownerId = videoId, contentType = "application/vnd.apple.mpegurl", createdBy = actorUserId),
                    UpsertMediaOutputResourceCommand(posterUrl, "IMAGE", ownerId = videoId, contentType = "image/jpeg", createdBy = actorUserId),
                ),
            )
        )
        if (completed != CompleteMediaPipelineResult.Succeeded) {
            throw BusinessException(ApiErrorCodes.RESOURCE_PROCESSING, "media fallback failed")
        }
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
        )

    private data class Actor(val userId: Long, val isAdmin: Boolean)

    private companion object {
        const val MAX_TITLE_LENGTH = 255
        const val MAX_SUMMARY_LENGTH = 2000
        const val MAX_REASON_LENGTH = 1000
        val TUTORIAL_STATUSES = setOf("DRAFT", "PUBLISHED", "ARCHIVED", "DELETED")
        val REVIEW_STATUSES = setOf("DRAFT", "PENDING_REVIEW", "APPROVED", "REJECTED", "WITHDRAWN")
        const val MAX_SOURCE_BYTES = 1024 * 1024L
        val EDITABLE_REVIEW_STATUS = setOf("DRAFT", "REJECTED", "WITHDRAWN")
        val SORTS = setOf("UPDATED_DESC", "CREATED_DESC", "PUBLISHED_DESC")
    }
}
