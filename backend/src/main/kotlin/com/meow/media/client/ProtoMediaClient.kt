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
import com.meow.media.proto.MediaRpcResponse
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
        return mapper.fromSubmitPipelineResponse(response.submitPipeline)
    }

    override fun getPipelineStatus(pipelineId: String): MediaPipelineStatusResult {
        val requestId = requestIdSupplier()
        val request = mapper.wrapGetPipelineStatusRequest(requestId, mapper.toGetPipelineStatusRequest(pipelineId))
        val response = call(requestId, request.toByteArray())
        return mapper.fromGetPipelineStatusResponse(response.getPipelineStatus)
    }

    override fun listPipelineEvents(pipelineId: String): List<MediaPipelineEventDto> {
        val requestId = requestIdSupplier()
        val request = mapper.wrapListPipelineEventsRequest(requestId, mapper.toListPipelineEventsRequest(pipelineId))
        val response = call(requestId, request.toByteArray())
        return mapper.fromListPipelineEventsResponse(response.listPipelineEvents)
    }

    override fun cancelPipeline(pipelineId: String): CancelMediaPipelineResult {
        val requestId = requestIdSupplier()
        val request = mapper.wrapCancelPipelineRequest(requestId, mapper.toCancelPipelineRequest(pipelineId))
        val response = call(requestId, request.toByteArray())
        return mapper.fromCancelPipelineResponse(response.cancelPipeline)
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
}
