package com.meow.media.orchestration.port

import com.meow.media.orchestration.dto.MediaPipelineCreateCommand
import com.meow.media.orchestration.dto.MediaPipelineSnapshot

interface MediaPipelinePort {
    fun create(command: MediaPipelineCreateCommand)

    fun markQueued(pipelineId: String)

    fun markRunning(pipelineId: String)

    fun markSucceeded(pipelineId: String)

    fun markFailed(pipelineId: String, reason: String?)

    fun markCanceled(pipelineId: String, reason: String?)

    fun findByPipelineId(pipelineId: String): MediaPipelineSnapshot?
}
