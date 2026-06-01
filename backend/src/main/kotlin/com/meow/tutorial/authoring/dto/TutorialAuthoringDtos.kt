package com.meow.tutorial.authoring.dto

data class CreateTutorialDraftRequest(
    val communityId: Long?,
    val title: String?,
    val summary: String? = null,
)

data class UpdateTutorialDraftRequest(
    val communityId: Long? = null,
    val title: String? = null,
    val summary: String? = null,
)

data class RejectTutorialReviewRequest(
    val reason: String? = null,
)

data class SubmitReviewResponse(
    val tutorialId: Long,
    val status: String,
    val reviewStatus: String,
)

data class AuthoringTutorialListResponse(
    val items: List<AuthoringTutorialListItemDTO>,
    val page: Int,
    val size: Int,
    val total: Long,
    val hasNext: Boolean,
)

data class AuthoringCommunityDTO(
    val id: Long,
    val name: String,
    val slug: String,
)

data class AuthoringVideoSummaryDTO(
    val id: Long,
    val status: String,
    val playbackType: String?,
    val durationMs: Long?,
)

data class AuthoringTutorialListItemDTO(
    val id: Long,
    val title: String,
    val summary: String?,
    val coverUrl: String?,
    val status: String,
    val reviewStatus: String,
    val rejectedReason: String?,
    val publishedAt: String?,
    val createdAt: String?,
    val updatedAt: String?,
    val community: AuthoringCommunityDTO?,
    val primaryVideo: AuthoringVideoSummaryDTO?,
    val hasSource: Boolean,
    val hasSubtitle: Boolean,
)

data class AuthoringTutorialDetailResponse(
    val id: Long,
    val communityId: Long,
    val authorUserId: Long,
    val title: String,
    val summary: String?,
    val status: String,
    val reviewStatus: String,
    val rejectedReason: String?,
    val cover: AuthoringResourceRef?,
    val source: AuthoringResourceRef?,
    val primaryVideo: AuthoringPrimaryVideo?,
    val tracks: List<AuthoringTrack>,
    val createdAt: String?,
    val updatedAt: String?,
    val coverUrl: String? = cover?.url,
    val sourceUrl: String? = source?.url,
    val publicSourceUrl: String? = null,
    val publishedAt: String? = null,
    val community: AuthoringCommunityDTO? = null,
)

data class AuthoringResourceRef(
    val resourceId: Long?,
    val url: String,
    val status: String?,
    val contentType: String?,
    val sha256: String?,
    val updatedAt: String? = null,
)

data class AuthoringPrimaryVideo(
    val id: Long,
    val sourceUrl: String?,
    val playbackUrl: String?,
    val posterUrl: String?,
    val status: String,
    val title: String? = null,
    val role: String? = null,
    val sortOrder: Int? = null,
    val playbackType: String? = null,
    val durationMs: Long? = null,
    val width: Int? = null,
    val height: Int? = null,
    val mediaSubmittedAt: String? = null,
    val mediaCompletedAt: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
)

data class AuthoringTrack(
    val id: Long?,
    val language: String,
    val label: String?,
    val kind: String,
    val rawUrl: String?,
    val vttUrl: String?,
    val status: String,
    val createdAt: String? = null,
    val updatedAt: String? = null,
)

data class SourceUpsertRequest(val content: String? = null)

data class SourceResponse(
    val tutorialId: Long,
    val sourceUrl: String?,
    val content: String?,
    val contentType: String,
    val updatedAt: String?,
)

data class SourceValidateRequest(val content: String? = null)

data class SourceValidationResultDTO(
    val valid: Boolean,
    val errors: List<ValidationIssueDTO>,
    val warnings: List<ValidationIssueDTO>,
    val stepCount: Int,
    val durationCoverageMs: Long?,
)

data class ValidationIssueDTO(
    val code: String,
    val message: String,
    val line: Int? = null,
    val severity: String,
)

data class TranscodeStatusDTO(
    val tutorialId: Long,
    val videoId: Long,
    val status: String,
    val pipelineStatus: String?,
    val pipelineId: String?,
    val playbackUrl: String?,
    val posterUrl: String?,
    val playbackType: String?,
    val durationMs: Long?,
    val width: Int?,
    val height: Int?,
    val mediaSubmittedAt: String?,
    val mediaCompletedAt: String?,
    val errorMessage: String?,
)

data class PreviewWorkspaceDTO(
    val tutorial: AuthoringTutorialDetailResponse,
    val author: Map<String, Any?>,
    val video: AuthoringPrimaryVideo,
    val source: SourceResponse?,
    val tracks: List<AuthoringTrack>,
    val stats: Map<String, Any?> = emptyMap(),
    val viewerState: Map<String, Any?> = emptyMap(),
)
