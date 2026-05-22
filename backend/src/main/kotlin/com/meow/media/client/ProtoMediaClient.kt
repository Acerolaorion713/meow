package com.meow.media.client

import com.google.protobuf.InvalidProtocolBufferException
import com.meow.media.client.dto.CancelMediaPipelineResult
import com.meow.media.client.dto.MediaPipelineEventDto
import com.meow.media.client.dto.MediaPipelineStatusResult
import com.meow.media.client.dto.SubmitMediaPipelineCommand
import com.meow.media.client.dto.SubmitMediaPipelineResult
import com.meow.media.client.exception.MediaClientException
import com.meow.media.client.exception.MediaUnavailableException
import com.meow.media.client.frame.MediaFrameTransport
import com.meow.media.proto.CancelPipelineResponse
import com.meow.media.proto.GetPipelineStatusResponse
import com.meow.media.proto.ListPipelineEventsResponse
import com.meow.media.proto.MediaRpcResponse
import com.meow.media.proto.SubmitPipelineResponse
import java.util.UUID

open class ProtoMediaClient(
    private val transport: MediaFrameTransport,
    private val mapper: MediaProtoMapper = MediaProtoMapper(),
    private val requestIdSupplier: () -> String = { UUID.randomUUID().toString() },
) : MediaClient {

    override fun submitPipeline(command: SubmitMediaPipelineCommand): SubmitMediaPipelineResult {
        val requestId = requestIdSupplier()
        val request = mapper.wrapSubmitPipelineRequest(requestId, mapper.toSubmitPipelineRequest(command))
        val response = call(requestId, request.toByteArray())
        val body = requireSubmitPipeline(response)
        return mapper.fromSubmitPipelineResponse(body, expectedPipelineId = command.pipelineId)
    }

    override fun getPipelineStatus(pipelineId: String): MediaPipelineStatusResult {
        val requestId = requestIdSupplier()
        val request = mapper.wrapGetPipelineStatusRequest(requestId, mapper.toGetPipelineStatusRequest(pipelineId))
        val response = call(requestId, request.toByteArray())
        val body = requireGetPipelineStatus(response)
        return mapper.fromGetPipelineStatusResponse(body, expectedPipelineId = pipelineId)
    }

    override fun listPipelineEvents(pipelineId: String): List<MediaPipelineEventDto> {
        val requestId = requestIdSupplier()
        val request = mapper.wrapListPipelineEventsRequest(requestId, mapper.toListPipelineEventsRequest(pipelineId))
        val response = call(requestId, request.toByteArray())
        val body = requireListPipelineEvents(response)
        return mapper.fromListPipelineEventsResponse(body, expectedPipelineId = pipelineId)
    }

    override fun cancelPipeline(pipelineId: String): CancelMediaPipelineResult {
        val requestId = requestIdSupplier()
        val request = mapper.wrapCancelPipelineRequest(requestId, mapper.toCancelPipelineRequest(pipelineId))
        val response = call(requestId, request.toByteArray())
        val body = requireCancelPipeline(response)
        return mapper.fromCancelPipelineResponse(body, expectedPipelineId = pipelineId)
    }

    private fun call(requestId: String, payload: ByteArray): MediaRpcResponse {
        val response = try {
            mapper.parseRpcResponse(transport.request(payload))
        } catch (ex: MediaUnavailableException) {
            throw ex
        } catch (ex: InvalidProtocolBufferException) {
            throw MediaClientException("Media RPC response is not a valid MediaRpcResponse", ex)
        } catch (ex: Exception) {
            throw MediaUnavailableException("Media transport request failed", ex)
        }

        if (response.requestId != requestId) {
            throw MediaClientException("Media RPC request_id mismatch: expected=$requestId actual=${response.requestId}")
        }
        if (!response.ok) {
            throw MediaClientException(response.errorMessage.ifBlank { "Media RPC failed" })
        }
        return response
    }

    private fun requireSubmitPipeline(response: MediaRpcResponse): SubmitPipelineResponse {
        if (!response.hasSubmitPipeline()) {
            throw MediaClientException("Media RPC missing submit_pipeline response body")
        }
        return response.submitPipeline
    }

    private fun requireGetPipelineStatus(response: MediaRpcResponse): GetPipelineStatusResponse {
        if (!response.hasGetPipelineStatus()) {
            throw MediaClientException("Media RPC missing get_pipeline_status response body")
        }
        return response.getPipelineStatus
    }

    private fun requireListPipelineEvents(response: MediaRpcResponse): ListPipelineEventsResponse {
        if (!response.hasListPipelineEvents()) {
            throw MediaClientException("Media RPC missing list_pipeline_events response body")
        }
        return response.listPipelineEvents
    }

    private fun requireCancelPipeline(response: MediaRpcResponse): CancelPipelineResponse {
        if (!response.hasCancelPipeline()) {
            throw MediaClientException("Media RPC missing cancel_pipeline response body")
        }
        return response.cancelPipeline
    }
}
