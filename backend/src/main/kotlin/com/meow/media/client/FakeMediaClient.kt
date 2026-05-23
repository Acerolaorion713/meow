package com.meow.media.client

import com.meow.media.client.dto.CancelMediaPipelineResult
import com.meow.media.client.dto.MediaPipelineEventDto
import com.meow.media.client.dto.MediaPipelineStatusResult
import com.meow.media.client.dto.MediaStageStatusDto
import com.meow.media.client.dto.SubmitMediaPipelineCommand
import com.meow.media.client.dto.SubmitMediaPipelineResult
import com.meow.media.pipeline.MediaPipelineStatus
import java.time.OffsetDateTime
import java.util.concurrent.ConcurrentHashMap

class FakeMediaClient : MediaClient {
    private val pipelines = ConcurrentHashMap<String, SubmitMediaPipelineCommand>()

    override fun submitPipeline(command: SubmitMediaPipelineCommand): SubmitMediaPipelineResult {
        pipelines[command.pipelineId] = command
        return SubmitMediaPipelineResult(
            pipelineId = command.pipelineId,
            status = MediaPipelineStatus.QUEUED,
            accepted = true,
        )
    }

    override fun getPipelineStatus(pipelineId: String): MediaPipelineStatusResult {
        val command = pipelines[pipelineId]
        val now = OffsetDateTime.now().toString()
        return MediaPipelineStatusResult(
            pipelineId = pipelineId,
            status = MediaPipelineStatus.SUCCEEDED,
            createdAt = now,
            updatedAt = now,
            startedAt = now,
            finishedAt = now,
            stages = command?.stages.orEmpty().map {
                MediaStageStatusDto(
                    stageId = it.stageId,
                    stageType = it.stageType,
                    status = MediaPipelineStatus.SUCCEEDED.name,
                    attemptCount = 1,
                    createdAt = now,
                    updatedAt = now,
                    startedAt = now,
                    finishedAt = now,
                )
            },
        )
    }

    override fun listPipelineEvents(pipelineId: String): List<MediaPipelineEventDto> =
        listOf(
            MediaPipelineEventDto(
                eventId = "fake-$pipelineId-succeeded",
                pipelineId = pipelineId,
                eventType = "PIPELINE_SUCCEEDED",
                message = "fake media pipeline completed",
                progress = 100,
                createdAt = OffsetDateTime.now().toString(),
            )
        )

    override fun cancelPipeline(pipelineId: String): CancelMediaPipelineResult =
        CancelMediaPipelineResult(
            pipelineId = pipelineId,
            accepted = true,
            status = MediaPipelineStatus.CANCELED,
            message = "fake media pipeline canceled",
        )
}
