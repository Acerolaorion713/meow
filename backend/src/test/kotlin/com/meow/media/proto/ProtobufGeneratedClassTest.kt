package com.meow.media.proto

import kotlin.test.assertEquals
import org.junit.jupiter.api.Test

class ProtobufGeneratedClassTest {

    @Test
    fun `generated protobuf classes are available`() {
        val request = MediaRpcRequest.newBuilder()
            .setRequestId("req-1")
            .setOperation("get_pipeline_status")
            .setGetPipelineStatus(
                GetPipelineStatusRequest.newBuilder()
                    .setPipelineId("pipeline-1")
                    .build()
            )
            .build()

        assertEquals("req-1", request.requestId)
        assertEquals("pipeline-1", request.getPipelineStatus.pipelineId)

        val parsed = MediaRpcRequest.parseFrom(request.toByteArray())

        assertEquals("req-1", parsed.requestId)
        assertEquals("get_pipeline_status", parsed.operation)
        assertEquals("pipeline-1", parsed.getPipelineStatus.pipelineId)
    }
}
