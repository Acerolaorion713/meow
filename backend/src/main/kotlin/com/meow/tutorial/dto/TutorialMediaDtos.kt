package com.meow.tutorial.dto

data class ReviewApproveResponse(
    val id: Long,
    val tutorialId: Long,
    val status: String,
    val reviewStatus: String,
    val publishedAt: String?,
    val videoId: Long,
    val pipelineId: String,
    val videoStatus: String,
    val pipelineStatus: String,
)

data class TutorialWorkspaceResponse(
    val tutorial: WorkspaceTutorialDto,
    val author: WorkspaceAuthorDto,
    val video: WorkspaceVideoDto?,
    val source: WorkspaceSourceDto?,
    val viewerState: WorkspaceViewerStateDto?,
)

data class WorkspaceTutorialDto(
    val id: Long,
    val title: String,
    val summary: String?,
    val cover: ResourceRefDto?,
    val durationMs: Long?,
    val publishedAt: String?,
    val stats: TutorialStatsDto,
    val status: String? = null,
    val reviewStatus: String? = null,
)

data class ResourceRefDto(
    val resourceId: Long?,
    val url: String,
)

data class TutorialStatsDto(
    val viewCount: Long,
    val likeCount: Long,
    val commentCount: Long,
    val saveCount: Long,
)

data class WorkspaceAuthorDto(
    val id: Long,
    val nickname: String,
    val avatar: ResourceRefDto?,
    val followerCount: Long,
    val followed: Boolean,
)

data class WorkspaceVideoDto(
    val id: Long,
    val resourceId: Long?,
    val status: String?,
    val playbackType: String,
    val playbackUrl: String?,
    val posterUrl: String?,
    val durationMs: Long?,
    val tracks: List<WorkspaceTrackDto>,
)

data class WorkspaceTrackDto(
    val srclang: String,
    val label: String?,
    val kind: String,
    val url: String,
    val format: String = "VTT",
    val default: Boolean = false,
)

data class WorkspaceSourceDto(
    val resourceId: Long?,
    val url: String,
    val contentType: String?,
    val sha256: String?,
    val updatedAt: String?,
)

data class WorkspaceViewerStateDto(
    val liked: Boolean,
    val saved: Boolean,
    val lastPositionMs: Long,
    val progressPercent: Double,
    val currentStepIndex: Int?,
)

data class ProgressPatchRequest(
    val lastPositionMs: Long,
    val progressPercent: Double,
    val currentStepIndex: Int? = null,
)

data class ProgressResponse(
    val tutorialId: Long,
    val lastPositionMs: Long,
    val progressPercent: Double,
    val currentStepIndex: Int?,
    val updatedAt: String,
)

data class TutorialNoteRequest(
    val content: String,
    val contentType: String = "MARKDOWN",
)

data class TutorialNoteResponse(
    val id: Long,
    val tutorialId: Long,
    val content: String,
    val contentType: String,
    val updatedAt: String,
)

data class TutorialLikeResponse(
    val tutorialId: Long,
    val liked: Boolean,
    val likeCount: Long,
)

data class TutorialSaveResponse(
    val tutorialId: Long,
    val saved: Boolean,
    val saveCount: Long,
)

data class UserFollowResponse(
    val userId: Long,
    val followed: Boolean,
    val followerCount: Long,
)

data class CreateCommentRequest(
    val content: String,
    val parentId: Long? = null,
)

data class CommentAuthorDto(
    val id: Long,
    val nickname: String,
    val avatar: ResourceRefDto?,
)

data class CanvasCommentDto(
    val id: Long,
    val content: String,
    val createdAt: String?,
    val parentId: Long?,
    val rootId: Long?,
    val replyCount: Long,
    val author: CommentAuthorDto,
    val replies: List<CanvasCommentDto>,
)

data class PageResponse<T>(
    val items: List<T>,
    val page: Int,
    val size: Int,
    val total: Long,
    val hasNext: Boolean,
)

data class HomeTutorialDto(
    val id: Long,
    val title: String,
    val summary: String?,
    val cover: ResourceRefDto?,
    val durationMs: Long?,
    val publishedAt: String?,
    val author: HomeAuthorDto,
    val stats: TutorialStatsDto,
    val viewerState: HomeViewerStateDto?,
)

data class HomeAuthorDto(
    val id: Long,
    val nickname: String,
    val avatar: ResourceRefDto?,
)

data class HomeViewerStateDto(
    val liked: Boolean,
    val saved: Boolean,
)

data class ContinueLearningDto(
    val tutorialId: Long,
    val title: String,
    val summary: String?,
    val cover: ResourceRefDto?,
    val author: HomeAuthorDto,
    val durationMs: Long?,
    val lastPositionMs: Long,
    val progressPercent: Double,
    val currentStepIndex: Int?,
    val updatedAt: String?,
)
