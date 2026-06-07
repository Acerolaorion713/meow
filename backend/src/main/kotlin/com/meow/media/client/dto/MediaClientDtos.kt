package com.meow.media.client.dto

import com.meow.media.pipeline.MediaPipelineStatus

data class SubmitMediaPipelineCommand(
    val pipelineId: String,
    val videoId: Long,
    val sourceObject: MediaObjectRef,
    val outputObject: MediaOutputRef,
    val subtitleInputs: List<MediaSubtitleInput> = emptyList(),
    val stages: List<MediaStagePlan>,
)

data class MediaObjectRef(
    val bucket: String,
    val key: String,
)

data class MediaOutputRef(
    val bucket: String,
    val prefix: String,
)

data class MediaSubtitleInput(
    val language: String,
    val bucket: String,
    val key: String,
    val format: String,
)

data class MediaStagePlan(
    val stageId: String,
    val stageType: String,
    val dependsOn: List<String> = emptyList(),
    val config: Map<String, String> = emptyMap(),
)

data class SubmitMediaPipelineResult(
    val pipelineId: String,
    val status: MediaPipelineStatus,
    val accepted: Boolean,
)

data class MediaPipelineStatusResult(
    val pipelineId: String,
    val status: MediaPipelineStatus,
    val errorMessage: String? = null,
    val durationMs: Long? = null,
    val width: Int? = null,
    val height: Int? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
    val startedAt: String? = null,
    val finishedAt: String? = null,
    val stages: List<MediaStageStatusDto> = emptyList(),
)

data class MediaStageStatusDto(
    val stageId: String,
    val stageType: String,
    val status: String,
    val errorMessage: String? = null,
    val attemptCount: Int = 0,
    val createdAt: String? = null,
    val updatedAt: String? = null,
    val startedAt: String? = null,
    val finishedAt: String? = null,
)

data class MediaPipelineEventDto(
    val eventId: String,
    val pipelineId: String,
    val stageId: String? = null,
    val eventType: String,
    val message: String,
    val progress: Int = 0,
    val createdAt: String? = null,
)

data class CancelMediaPipelineResult(
    val pipelineId: String,
    val accepted: Boolean,
    val status: MediaPipelineStatus? = null,
    val message: String? = null,
)
