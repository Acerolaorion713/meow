package com.meow.media.client

import com.meow.media.client.dto.CancelMediaPipelineResult
import com.meow.media.client.dto.MediaPipelineEventDto
import com.meow.media.client.dto.MediaPipelineStatusResult
import com.meow.media.client.dto.SubmitMediaPipelineCommand
import com.meow.media.client.dto.SubmitMediaPipelineResult
import com.meow.media.client.exception.MediaClientDisabledException

class NoopMediaClient : MediaClient {
    override fun submitPipeline(command: SubmitMediaPipelineCommand): SubmitMediaPipelineResult {
        throw MediaClientDisabledException()
    }

    override fun getPipelineStatus(pipelineId: String): MediaPipelineStatusResult {
        throw MediaClientDisabledException()
    }

    override fun listPipelineEvents(pipelineId: String): List<MediaPipelineEventDto> {
        throw MediaClientDisabledException()
    }

    override fun cancelPipeline(pipelineId: String): CancelMediaPipelineResult {
        throw MediaClientDisabledException()
    }
}
