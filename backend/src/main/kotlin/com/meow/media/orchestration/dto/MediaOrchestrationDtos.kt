package com.meow.media.orchestration.dto

data class MediaVideoSnapshot(
    val videoId: Long,
    val tutorialId: Long?,
    val sourceUrl: String,
    val playbackUrl: String? = null,
    val posterUrl: String? = null,
    val playbackType: String = "HLS",
    val durationMs: Long? = null,
    val width: Int? = null,
    val height: Int? = null,
    val status: String,
)

data class MediaTrackSnapshot(
    val id: Long?,
    val videoId: Long,
    val language: String,
    val kind: String = "SUBTITLE",
    val rawUrl: String,
    val vttUrl: String? = null,
    val status: String,
    val format: String,
)

data class MediaPipelineSnapshot(
    val pipelineId: String,
    val videoId: Long,
    val tutorialId: Long?,
    val sourceUrl: String,
    val outputPrefixUrl: String,
    val status: String,
    val submittedBy: Long,
    val reviewRecordId: Long?,
    val errorMessage: String?,
)

data class MediaPipelineCreateCommand(
    val pipelineId: String,
    val videoId: Long,
    val tutorialId: Long?,
    val sourceUrl: String,
    val outputPrefixUrl: String,
    val status: String = "CREATED",
    val submittedBy: Long,
    val reviewRecordId: Long?,
)

data class UpsertMediaResourceCommand(
    val url: String,
    val resourceType: String,
    val ownerType: String = "VIDEO",
    val ownerId: Long,
    val visibility: String = "PUBLIC",
    val status: String = "READY",
    val contentType: String?,
    val createdBy: Long,
)

data class MediaPipelineSubmissionResult(
    val pipelineId: String,
    val videoId: Long,
    val status: String,
)

data class MediaPipelineSyncResult(
    val pipelineId: String,
    val status: String,
    val videoStatus: String?,
)
