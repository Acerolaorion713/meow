package com.meow.media.orchestration.port

import com.meow.media.orchestration.dto.UpsertMediaResourceCommand

interface MediaPipelineCompletionPort {
    fun complete(command: CompleteMediaPipelinePortCommand)
}

data class CompleteMediaPipelinePortCommand(
    val pipelineId: String,
    val videoId: Long,
    val playbackUrl: String,
    val posterUrl: String?,
    val tracks: List<CompleteMediaTrackPortOutput>,
    val outputResources: List<UpsertMediaResourceCommand>,
)

data class CompleteMediaTrackPortOutput(
    val language: String,
    val vttUrl: String,
)
