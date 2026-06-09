package com.meow.gateway.query

data class FindMediaWorkspaceQuery(val tutorialId: Long)

data class MediaWorkspaceSnapshot(
    val tutorial: WorkspaceTutorialSnapshot,
    val video: WorkspaceVideoSnapshot?,
)

data class WorkspaceTutorialSnapshot(
    val id: Long,
    val title: String,
    val summary: String?,
    val coverUrl: String?,
    val sourceUrl: String?,
    val publicSourceUrl: String?,
    val sourceUpdatedAt: java.time.OffsetDateTime?,
    val publishedAt: java.time.OffsetDateTime?,
    val status: String,
    val reviewStatus: String,
    val deleted: Boolean,
    val authorUserId: Long,
)

data class WorkspaceVideoSnapshot(
    val id: Long,
    val status: String,
    val playbackType: String,
    val playbackUrl: String?,
    val posterUrl: String?,
    val durationMs: Long?,
    val tracks: List<WorkspaceTrackSnapshot>,
)

data class WorkspaceTrackSnapshot(
    val language: String,
    val label: String?,
    val kind: String,
    val url: String,
)

fun DataQuery.findMediaWorkspace(query: FindMediaWorkspaceQuery): MediaWorkspaceSnapshot? =
    workspaceReader.findMediaWorkspace(query)
