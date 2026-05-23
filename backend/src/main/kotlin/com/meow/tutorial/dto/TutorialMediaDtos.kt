package com.meow.tutorial.dto

data class ReviewApproveResponse(
    val tutorialId: Long,
    val videoId: Long,
    val pipelineId: String,
    val videoStatus: String,
    val pipelineStatus: String,
)

data class TutorialWorkspaceResponse(
    val tutorial: WorkspaceTutorialDto,
    val video: WorkspaceVideoDto?,
)

data class WorkspaceTutorialDto(
    val id: Long,
    val title: String,
    val summary: String?,
    val status: String,
    val reviewStatus: String,
)

data class WorkspaceVideoDto(
    val id: Long,
    val status: String,
    val playbackType: String,
    val playbackUrl: String?,
    val posterUrl: String?,
    val tracks: List<WorkspaceTrackDto>,
)

data class WorkspaceTrackDto(
    val language: String,
    val label: String?,
    val kind: String,
    val url: String,
)
