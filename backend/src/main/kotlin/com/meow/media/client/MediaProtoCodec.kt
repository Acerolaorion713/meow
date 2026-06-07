package com.meow.media.client

import com.meow.media.client.dto.CancelMediaPipelineResult
import com.meow.media.client.dto.MediaPipelineEventDto
import com.meow.media.client.dto.MediaPipelineStatusResult
import com.meow.media.client.dto.MediaStageStatusDto
import com.meow.media.client.dto.SubmitMediaPipelineCommand
import com.meow.media.client.dto.SubmitMediaPipelineResult
import com.meow.media.client.exception.MediaClientException
import com.meow.media.pipeline.MediaStatusTranslator
import com.meow.media.proto.CancelPipelineRequest
import com.meow.media.proto.CancelPipelineResponse
import com.meow.media.proto.GetPipelineStatusRequest
import com.meow.media.proto.GetPipelineStatusResponse
import com.meow.media.proto.ListPipelineEventsRequest
import com.meow.media.proto.ListPipelineEventsResponse
import com.meow.media.proto.MediaRpcRequest
import com.meow.media.proto.MediaRpcResponse
import com.meow.media.proto.ObjectRef
import com.meow.media.proto.PipelinePlan
import com.meow.media.proto.PipelineStagePlan
import com.meow.media.proto.StageConfig
import com.meow.media.proto.SubmitPipelineRequest
import com.meow.media.proto.SubmitPipelineResponse
import com.meow.media.proto.SubtitleInput

class MediaProtoCodec {

    fun toSubmitPipelineRequest(command: SubmitMediaPipelineCommand): SubmitPipelineRequest {
        val plan = PipelinePlan.newBuilder()
            .setPipelineId(command.pipelineId)
            .setVideoId(command.videoId.toString())
            .setSourceObject(
                ObjectRef.newBuilder()
                    .setBucket(command.sourceObject.bucket)
                    .setKey(command.sourceObject.key)
                    .build()
            )
            .setOutputObject(
                ObjectRef.newBuilder()
                    .setBucket(command.outputObject.bucket)
                    .setPrefix(command.outputObject.prefix)
                    .build()
            )
            .addAllStages(
                command.stages.map { stage ->
                    PipelineStagePlan.newBuilder()
                        .setStageId(stage.stageId)
                        .setStageType(stage.stageType)
                        .addAllDependsOn(stage.dependsOn)
                        .setConfig(StageConfig.newBuilder().putAllFields(stage.config).build())
                        .build()
                }
            )
            .addAllSubtitleInputs(
                command.subtitleInputs.map { subtitle ->
                    SubtitleInput.newBuilder()
                        .setLanguage(subtitle.language)
                        .setBucket(subtitle.bucket)
                        .setKey(subtitle.key)
                        .setFormat(subtitle.format)
                        .build()
                }
            )
            .build()

        return SubmitPipelineRequest.newBuilder()
            .setPlan(plan)
            .build()
    }

    fun fromSubmitPipelineResponse(
        response: SubmitPipelineResponse,
        expectedPipelineId: String? = null,
    ): SubmitMediaPipelineResult {
        if (response.pipelineId.isBlank()) {
            throw MediaClientException(
                "Media RPC submit_pipeline pipeline_id must not be blank"
            )
        }
        if (expectedPipelineId != null && response.pipelineId != expectedPipelineId) {
            throw MediaClientException(
                "Media RPC submit_pipeline pipeline_id mismatch: expected=$expectedPipelineId actual=${response.pipelineId}"
            )
        }
        return SubmitMediaPipelineResult(
            pipelineId = response.pipelineId,
            status = MediaStatusTranslator.fromProtoName(response.status),
            accepted = true,
        )
    }

    fun toGetPipelineStatusRequest(pipelineId: String): GetPipelineStatusRequest {
        return GetPipelineStatusRequest.newBuilder()
            .setPipelineId(pipelineId)
            .build()
    }

    fun fromGetPipelineStatusResponse(
        response: GetPipelineStatusResponse,
        expectedPipelineId: String? = null,
    ): MediaPipelineStatusResult {
        requirePipelineId(
            operation = "get_pipeline_status",
            actualPipelineId = response.pipelineId,
            expectedPipelineId = expectedPipelineId,
        )
        return MediaPipelineStatusResult(
            pipelineId = response.pipelineId,
            status = MediaStatusTranslator.fromProtoName(response.status),
            errorMessage = response.errorMessage.ifBlank { null },
            durationMs = response.durationMs.takeIf { it > 0 },
            width = response.width.takeIf { it > 0 },
            height = response.height.takeIf { it > 0 },
            createdAt = response.createdAt.ifBlank { null },
            updatedAt = response.updatedAt.ifBlank { null },
            startedAt = response.startedAt.ifBlank { null },
            finishedAt = response.finishedAt.ifBlank { null },
            stages = response.stagesList.map { stage ->
                MediaStageStatusDto(
                    stageId = stage.stageId,
                    stageType = stage.stageType,
                    status = stage.status,
                    errorMessage = stage.errorMessage.ifBlank { null },
                    attemptCount = stage.attemptCount,
                    createdAt = stage.createdAt.ifBlank { null },
                    updatedAt = stage.updatedAt.ifBlank { null },
                    startedAt = stage.startedAt.ifBlank { null },
                    finishedAt = stage.finishedAt.ifBlank { null },
                )
            },
        )
    }

    fun toListPipelineEventsRequest(pipelineId: String): ListPipelineEventsRequest {
        return ListPipelineEventsRequest.newBuilder()
            .setPipelineId(pipelineId)
            .build()
    }

    fun fromListPipelineEventsResponse(
        response: ListPipelineEventsResponse,
        expectedPipelineId: String? = null,
    ): List<MediaPipelineEventDto> {
        return response.eventsList.map { event ->
            requirePipelineId(
                operation = "list_pipeline_events",
                actualPipelineId = event.pipelineId,
                expectedPipelineId = expectedPipelineId,
            )
            MediaPipelineEventDto(
                eventId = event.eventId,
                pipelineId = event.pipelineId,
                stageId = event.stageId.ifBlank { null },
                eventType = event.eventType,
                message = event.message,
                progress = event.progress,
                createdAt = event.createdAt.ifBlank { null },
            )
        }
    }

    fun toCancelPipelineRequest(pipelineId: String): CancelPipelineRequest {
        return CancelPipelineRequest.newBuilder()
            .setPipelineId(pipelineId)
            .build()
    }

    fun fromCancelPipelineResponse(
        response: CancelPipelineResponse,
        expectedPipelineId: String? = null,
    ): CancelMediaPipelineResult {
        requirePipelineId(
            operation = "cancel_pipeline",
            actualPipelineId = response.pipelineId,
            expectedPipelineId = expectedPipelineId,
        )
        return CancelMediaPipelineResult(
            pipelineId = response.pipelineId,
            accepted = response.accepted,
            status = response.status.takeIf { it.isNotBlank() }?.let { MediaStatusTranslator.fromProtoName(it) },
            message = response.message.ifBlank { null },
        )
    }

    fun wrapSubmitPipelineRequest(requestId: String, body: SubmitPipelineRequest): MediaRpcRequest {
        return MediaRpcRequest.newBuilder()
            .setRequestId(requestId)
            .setOperation(OP_SUBMIT_PIPELINE)
            .setSubmitPipeline(body)
            .build()
    }

    fun wrapGetPipelineStatusRequest(requestId: String, body: GetPipelineStatusRequest): MediaRpcRequest {
        return MediaRpcRequest.newBuilder()
            .setRequestId(requestId)
            .setOperation(OP_GET_PIPELINE_STATUS)
            .setGetPipelineStatus(body)
            .build()
    }

    fun wrapListPipelineEventsRequest(requestId: String, body: ListPipelineEventsRequest): MediaRpcRequest {
        return MediaRpcRequest.newBuilder()
            .setRequestId(requestId)
            .setOperation(OP_LIST_PIPELINE_EVENTS)
            .setListPipelineEvents(body)
            .build()
    }

    fun wrapCancelPipelineRequest(requestId: String, body: CancelPipelineRequest): MediaRpcRequest {
        return MediaRpcRequest.newBuilder()
            .setRequestId(requestId)
            .setOperation(OP_CANCEL_PIPELINE)
            .setCancelPipeline(body)
            .build()
    }

    fun parseRpcResponse(payload: ByteArray): MediaRpcResponse = MediaRpcResponse.parseFrom(payload)

    private fun requirePipelineId(
        operation: String,
        actualPipelineId: String,
        expectedPipelineId: String?,
    ) {
        if (actualPipelineId.isBlank()) {
            throw MediaClientException("Media RPC $operation pipeline_id must not be blank")
        }
        if (expectedPipelineId != null && actualPipelineId != expectedPipelineId) {
            throw MediaClientException(
                "Media RPC $operation pipeline_id mismatch: expected=$expectedPipelineId actual=$actualPipelineId"
            )
        }
    }

    companion object {
        const val OP_SUBMIT_PIPELINE = "submit_pipeline"
        const val OP_GET_PIPELINE_STATUS = "get_pipeline_status"
        const val OP_LIST_PIPELINE_EVENTS = "list_pipeline_events"
        const val OP_CANCEL_PIPELINE = "cancel_pipeline"
    }
}
