package com.meow.media.client

import com.meow.media.client.dto.CancelMediaPipelineResult
import com.meow.media.client.dto.MediaPipelineEventDto
import com.meow.media.client.dto.MediaPipelineStatusResult
import com.meow.media.client.dto.SubmitMediaPipelineCommand
import com.meow.media.client.dto.SubmitMediaPipelineResult
import com.meow.media.pipeline.MediaPipelineStatus

class StubMediaClient : MediaClient {
    val submittedCommands = mutableListOf<SubmitMediaPipelineCommand>()
    var status: MediaPipelineStatus = MediaPipelineStatus.QUEUED
    var events: List<MediaPipelineEventDto> = emptyList()

    override fun submitPipeline(command: SubmitMediaPipelineCommand): SubmitMediaPipelineResult {
        submittedCommands += command
        return SubmitMediaPipelineResult(
            pipelineId = command.pipelineId,
            status = MediaPipelineStatus.QUEUED,
            accepted = true,
        )
    }

    override fun getPipelineStatus(pipelineId: String): MediaPipelineStatusResult {
        return MediaPipelineStatusResult(
            pipelineId = pipelineId,
            status = status,
        )
    }

    override fun listPipelineEvents(pipelineId: String): List<MediaPipelineEventDto> = events

    override fun cancelPipeline(pipelineId: String): CancelMediaPipelineResult {
        return CancelMediaPipelineResult(
            pipelineId = pipelineId,
            accepted = true,
            status = MediaPipelineStatus.CANCELED,
        )
    }
}
