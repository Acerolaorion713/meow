package com.meow.media.pipeline

import com.meow.media.client.exception.MediaClientException

enum class MediaPipelineStatus {
    CREATED,
    QUEUED,
    RUNNING,
    CANCELING,
    CANCELED,
    SUCCEEDED,
    FAILED,
    DISABLED,
    UNKNOWN,
}

object MediaStatusTranslator {
    fun fromProtoName(name: String): MediaPipelineStatus {
        return when (name.trim().uppercase()) {
            "PIPELINE_STATUS_CREATED", "CREATED" -> MediaPipelineStatus.CREATED
            "PIPELINE_STATUS_QUEUED", "QUEUED" -> MediaPipelineStatus.QUEUED
            "PIPELINE_STATUS_RUNNING", "RUNNING" -> MediaPipelineStatus.RUNNING
            "PIPELINE_STATUS_CANCELING", "CANCELING" -> MediaPipelineStatus.CANCELING
            "PIPELINE_STATUS_CANCELED", "CANCELED" -> MediaPipelineStatus.CANCELED
            "PIPELINE_STATUS_SUCCEEDED", "SUCCEEDED" -> MediaPipelineStatus.SUCCEEDED
            "PIPELINE_STATUS_FAILED", "FAILED" -> MediaPipelineStatus.FAILED
            "DISABLED" -> MediaPipelineStatus.DISABLED
            "UNKNOWN", "PIPELINE_STATUS_UNSPECIFIED" -> MediaPipelineStatus.UNKNOWN
            else -> throw MediaClientException("Unknown media pipeline status: $name")
        }
    }

    fun toVideoStatus(status: MediaPipelineStatus): String {
        return when (status) {
            MediaPipelineStatus.CREATED,
            MediaPipelineStatus.QUEUED,
            MediaPipelineStatus.RUNNING,
            MediaPipelineStatus.CANCELING,
            -> "PROCESSING"
            MediaPipelineStatus.SUCCEEDED -> "READY"
            MediaPipelineStatus.FAILED,
            MediaPipelineStatus.CANCELED,
            MediaPipelineStatus.DISABLED,
            -> "FAILED"
            MediaPipelineStatus.UNKNOWN -> throw MediaClientException("Cannot map UNKNOWN to videos.status")
        }
    }

    fun toTrackStatus(status: MediaPipelineStatus): String {
        return when (status) {
            MediaPipelineStatus.CREATED,
            MediaPipelineStatus.QUEUED,
            MediaPipelineStatus.RUNNING,
            MediaPipelineStatus.CANCELING,
            -> "PROCESSING"
            MediaPipelineStatus.SUCCEEDED -> "READY"
            MediaPipelineStatus.FAILED,
            MediaPipelineStatus.CANCELED,
            MediaPipelineStatus.DISABLED,
            -> "FAILED"
            MediaPipelineStatus.UNKNOWN -> throw MediaClientException("Cannot map UNKNOWN to video_tracks.status")
        }
    }

    fun toMediaPipelineDbStatus(status: MediaPipelineStatus): String {
        return when (status) {
            MediaPipelineStatus.CREATED -> "CREATED"
            MediaPipelineStatus.QUEUED -> "QUEUED"
            MediaPipelineStatus.RUNNING,
            MediaPipelineStatus.CANCELING,
            -> "RUNNING"
            MediaPipelineStatus.SUCCEEDED -> "SUCCEEDED"
            MediaPipelineStatus.FAILED,
            MediaPipelineStatus.DISABLED,
            -> "FAILED"
            MediaPipelineStatus.CANCELED -> "CANCELED"
            MediaPipelineStatus.UNKNOWN -> throw MediaClientException("Cannot map UNKNOWN to media_pipelines.status")
        }
    }
}
