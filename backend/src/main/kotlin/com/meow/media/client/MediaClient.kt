package com.meow.media.client

import com.meow.media.client.dto.CancelMediaPipelineResult
import com.meow.media.client.dto.MediaPipelineEventDto
import com.meow.media.client.dto.MediaPipelineStatusResult
import com.meow.media.client.dto.SubmitMediaPipelineCommand
import com.meow.media.client.dto.SubmitMediaPipelineResult

interface MediaClient {
    fun submitPipeline(command: SubmitMediaPipelineCommand): SubmitMediaPipelineResult

    fun getPipelineStatus(pipelineId: String): MediaPipelineStatusResult

    fun listPipelineEvents(pipelineId: String): List<MediaPipelineEventDto>

    fun cancelPipeline(pipelineId: String): CancelMediaPipelineResult
}
