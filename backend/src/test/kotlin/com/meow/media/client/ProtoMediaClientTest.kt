package com.meow.media.client

import com.meow.media.client.dto.MediaObjectRef
import com.meow.media.client.dto.MediaOutputRef
import com.meow.media.client.dto.MediaStagePlan
import com.meow.media.client.dto.SubmitMediaPipelineCommand
import com.meow.media.client.exception.MediaClientException
import com.meow.media.client.exception.MediaUnavailableException
import com.meow.media.client.frame.MediaFrameTransport
import com.meow.media.pipeline.MediaPipelineStatus
import com.meow.media.proto.CancelPipelineResponse
import com.meow.media.proto.GetPipelineStatusResponse
import com.meow.media.proto.ListPipelineEventsResponse
import com.meow.media.proto.MediaRpcRequest
import com.meow.media.proto.MediaRpcResponse
import com.meow.media.proto.PipelineEventInfo
import com.meow.media.proto.SubmitPipelineResponse
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import org.junit.jupiter.api.Test

class ProtoMediaClientTest {

    @Test
    fun `submit sends protobuf request bytes and parses response`() {
        val transport = FakeTransport { request ->
            assertEquals("submit_pipeline", request.operation)
            assertEquals("pipeline-501", request.submitPipeline.plan.pipelineId)
            assertEquals("videos/501/raw/source.mp4", request.submitPipeline.plan.sourceObject.key)

            MediaRpcResponse.newBuilder()
                .setRequestId(request.requestId)
                .setOk(true)
                .setSubmitPipeline(
                    SubmitPipelineResponse.newBuilder()
                        .setPipelineId("pipeline-501")
                        .setStatus("PIPELINE_STATUS_QUEUED")
                        .build()
                )
                .build()
        }
        val client = ProtoMediaClient(transport, requestIdSupplier = { "req-submit" })

        val result = client.submitPipeline(command())

        assertEquals(1, transport.requests.size)
        assertEquals("req-submit", transport.requests.first().requestId)
        assertEquals(MediaPipelineStatus.QUEUED, result.status)
    }

    @Test
    fun `status events and cancel parse protobuf responses`() {
        val transport = FakeTransport { request ->
            when (request.operation) {
                "get_pipeline_status" -> MediaRpcResponse.newBuilder()
                    .setRequestId(request.requestId)
                    .setOk(true)
                    .setGetPipelineStatus(
                        GetPipelineStatusResponse.newBuilder()
                            .setPipelineId(request.getPipelineStatus.pipelineId)
                            .setStatus("PIPELINE_STATUS_RUNNING")
                            .build()
                    )
                    .build()
                "list_pipeline_events" -> MediaRpcResponse.newBuilder()
                    .setRequestId(request.requestId)
                    .setOk(true)
                    .setListPipelineEvents(
                        ListPipelineEventsResponse.newBuilder()
                            .addEvents(
                                PipelineEventInfo.newBuilder()
                                    .setPipelineId(request.listPipelineEvents.pipelineId)
                                    .setEventType("pipeline_queued")
                                    .setMessage("queued")
                                    .build()
                            )
                            .build()
                    )
                    .build()
                "cancel_pipeline" -> MediaRpcResponse.newBuilder()
                    .setRequestId(request.requestId)
                    .setOk(true)
                    .setCancelPipeline(
                        CancelPipelineResponse.newBuilder()
                            .setPipelineId(request.cancelPipeline.pipelineId)
                            .setAccepted(true)
                            .setStatus("PIPELINE_STATUS_CANCELED")
                            .build()
                    )
                    .build()
                else -> error("unexpected operation ${request.operation}")
            }
        }
        val client = ProtoMediaClient(transport, requestIdSupplier = { "req-${transport.requests.size + 1}" })

        assertEquals(MediaPipelineStatus.RUNNING, client.getPipelineStatus("pipeline-501").status)
        assertEquals("pipeline_queued", client.listPipelineEvents("pipeline-501").first().eventType)
        assertEquals(MediaPipelineStatus.CANCELED, client.cancelPipeline("pipeline-501").status)
    }

    @Test
    fun `rpc error response throws media client exception`() {
        val client = ProtoMediaClient(
            FakeTransport { request ->
                MediaRpcResponse.newBuilder()
                    .setRequestId(request.requestId)
                    .setOk(false)
                    .setErrorMessage("pipeline conflict")
                    .build()
            }
        )

        assertFailsWith<MediaClientException> {
            client.submitPipeline(command())
        }
    }

    @Test
    fun `transport exception is wrapped as unavailable`() {
        val client = ProtoMediaClient(
            object : MediaFrameTransport {
                override fun request(payload: ByteArray): ByteArray {
                    throw IllegalStateException("socket unavailable")
                }
            }
        )

        assertFailsWith<MediaUnavailableException> {
            client.submitPipeline(command())
        }
    }

    @Test
    fun `invalid protobuf response is wrapped as media client exception`() {
        val client = ProtoMediaClient(
            object : MediaFrameTransport {
                override fun request(payload: ByteArray): ByteArray = byteArrayOf(1, 2, 3)
            }
        )

        assertFailsWith<MediaClientException> {
            client.submitPipeline(command())
        }
    }

    private class FakeTransport(
        private val handler: (MediaRpcRequest) -> MediaRpcResponse,
    ) : MediaFrameTransport {
        val requests = mutableListOf<MediaRpcRequest>()

        override fun request(payload: ByteArray): ByteArray {
            val request = MediaRpcRequest.parseFrom(payload)
            requests += request
            return handler(request).toByteArray()
        }
    }

    private fun command(): SubmitMediaPipelineCommand {
        return SubmitMediaPipelineCommand(
            pipelineId = "pipeline-501",
            videoId = 501,
            sourceObject = MediaObjectRef(bucket = "private", key = "videos/501/raw/source.mp4"),
            outputObject = MediaOutputRef(bucket = "public", prefix = "videos/501/"),
            stages = listOf(
                MediaStagePlan(
                    stageId = "pipeline-501-prepare_workspace",
                    stageType = "prepare_workspace",
                )
            ),
        )
    }
}
