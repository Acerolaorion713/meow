package com.meow.tutorial.authoring.dto

import com.fasterxml.jackson.annotation.JsonProperty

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
    val id: Long,
    val tutorialId: Long,
    val status: String,
    val reviewStatus: String,
    val rejectedReason: String? = null,
    val updatedAt: String? = null,
    val publishedAt: String? = null,
    val deletedAt: String? = null,
    val canRestore: Boolean? = null,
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
    val playbackUrl: String? = null,
    val posterUrl: String? = null,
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
    val deletedAt: String? = null,
    val createdAt: String?,
    val updatedAt: String?,
    val community: AuthoringCommunityDTO?,
    val primaryVideo: AuthoringVideoSummaryDTO?,
    val hasSource: Boolean,
    val hasSubtitle: Boolean,
    val canEdit: Boolean? = null,
    val canRestore: Boolean? = null,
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
    val deletedAt: String? = null,
    val community: AuthoringCommunityDTO? = null,
)

data class AuthoringResourceRef(
    val resourceId: Long?,
    val url: String,
    val resourceType: String? = null,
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
    val videoId: Long,
    val language: String,
    val label: String?,
    val kind: String,
    @get:JsonProperty("isDefault")
    val isDefault: Boolean,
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
    val sha256: String?,
    val updatedAt: String?,
)

data class SourceValidateRequest(val content: String? = null)

data class SourceValidationResultDTO(
    val valid: Boolean,
    val errors: List<ValidationIssueDTO>,
    val hints: List<ValidationIssueDTO>,
    val warnings: List<ValidationIssueDTO>,
    val stepCount: Int,
    val durationCoverageMs: Long?,
)

data class ValidationIssueDTO(
    val code: String,
    val message: String,
    val line: Int? = null,
    val severity: String,
    val stepIndex: Int? = null,
    val stepTitle: String? = null,
    val suggestion: String? = null,
)

data class AuthoringPipelineDTO(
    val pipelineId: String?,
    val status: String?,
    val errorMessage: String?,
    val submittedAt: String?,
    val completedAt: String?,
)

data class TranscodeStatusDTO(
    val tutorialId: Long,
    val videoId: Long,
    val videoStatus: String,
    val pipeline: AuthoringPipelineDTO?,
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
    val tutorial: PreviewTutorialDTO,
    val author: PreviewAuthorDTO,
    val video: PreviewVideoDTO,
    val source: PreviewSourceDTO?,
    val viewerState: PreviewViewerStateDTO,
    val tracks: List<AuthoringTrack> = emptyList(),
    val stats: Map<String, Any?> = emptyMap(),
)

data class PreviewTutorialDTO(
    val id: Long,
    val title: String,
    val summary: String?,
    val coverUrl: String?,
    val status: String,
    val reviewStatus: String,
    val stats: PreviewTutorialStatsDTO,
)

data class PreviewTutorialStatsDTO(
    val viewCount: Long = 0,
    val likeCount: Long = 0,
    val commentCount: Long = 0,
    val saveCount: Long = 0,
)

data class PreviewAuthorDTO(
    val id: Long,
    val nickname: String,
    val avatarUrl: String?,
    val avatar: String? = avatarUrl,
)

data class PreviewVideoDTO(
    val id: Long,
    val playbackType: String?,
    val playbackUrl: String,
    val posterUrl: String?,
    val durationMs: Long,
    val status: String,
    val tracks: List<PreviewTrackDTO>,
)

data class PreviewTrackDTO(
    val kind: String = "subtitles",
    val label: String?,
    val srclang: String,
    val url: String?,
    val format: String = "VTT",
    val default: Boolean,
)

data class PreviewSourceDTO(
    val url: String,
    val contentType: String,
    val updatedAt: String?,
)

data class PreviewViewerStateDTO(
    val liked: Boolean = false,
    val saved: Boolean = false,
    val lastPositionMs: Long = 0,
    val progressPercent: Int = 0,
    val currentStepIndex: Int = 0,
)
