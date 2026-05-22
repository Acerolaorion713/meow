package com.meow.media.client

import com.meow.media.client.dto.MediaObjectRef
import com.meow.media.client.dto.MediaOutputRef
import com.meow.media.client.dto.MediaStagePlan
import com.meow.media.client.dto.SubmitMediaPipelineCommand
import com.meow.media.client.exception.MediaClientException
import com.meow.media.client.dto.MediaSubtitleInput as ClientSubtitleInput
import com.meow.media.pipeline.MediaPipelineStatus
import com.meow.media.proto.CancelPipelineResponse
import com.meow.media.proto.GetPipelineStatusResponse
import com.meow.media.proto.ListPipelineEventsResponse
import com.meow.media.proto.PipelineEventInfo
import com.meow.media.proto.PipelineStageInfo
import com.meow.media.proto.SubmitPipelineResponse
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test

class MediaProtoMapperTest {

    private val mapper = MediaProtoMapper()

    @Test
    fun `maps submit command to proto request`() {
        val request = mapper.toSubmitPipelineRequest(command())

        assertEquals("pipeline-501", request.plan.pipelineId)
        assertEquals("501", request.plan.videoId)
        assertEquals("private", request.plan.sourceObject.bucket)
        assertEquals("videos/501/raw/source.mp4", request.plan.sourceObject.key)
        assertEquals("public", request.plan.outputObject.bucket)
        assertEquals("videos/501/", request.plan.outputObject.prefix)
        assertEquals("prepare_workspace", request.plan.stagesList.first().stageType)
        assertEquals("zh", request.plan.subtitleInputsList.first().language)
        assertEquals("videos/501/raw/subtitles/zh.srt", request.plan.subtitleInputsList.first().key)
    }

    @Test
    fun `maps submit response to result`() {
        val result = mapper.fromSubmitPipelineResponse(
            SubmitPipelineResponse.newBuilder()
                .setPipelineId("pipeline-501")
                .setStatus("PIPELINE_STATUS_QUEUED")
                .build()
        )

        assertEquals("pipeline-501", result.pipelineId)
        assertEquals(MediaPipelineStatus.QUEUED, result.status)
        assertTrue(result.accepted)
    }

    @Test
    fun `unknown submit response status throws`() {
        assertFailsWith<MediaClientException> {
            mapper.fromSubmitPipelineResponse(
                SubmitPipelineResponse.newBuilder()
                    .setPipelineId("pipeline-501")
                    .setStatus("PIPELINE_STATUS_NOT_REAL")
                    .build()
            )
        }
    }

    @Test
    fun `maps get status request and response`() {
        val request = mapper.toGetPipelineStatusRequest("pipeline-501")
        val result = mapper.fromGetPipelineStatusResponse(
            GetPipelineStatusResponse.newBuilder()
                .setPipelineId("pipeline-501")
                .setStatus("PIPELINE_STATUS_RUNNING")
                .addStages(
                    PipelineStageInfo.newBuilder()
                        .setStageId("pipeline-501-probe_source")
                        .setStageType("probe_source")
                        .setStatus("STAGE_STATUS_RUNNING")
                        .build()
                )
                .build()
        )

        assertEquals("pipeline-501", request.pipelineId)
        assertEquals(MediaPipelineStatus.RUNNING, result.status)
        assertEquals("pipeline-501-probe_source", result.stages.first().stageId)
        assertEquals("STAGE_STATUS_RUNNING", result.stages.first().status)
    }

    @Test
    fun `maps list events request and response`() {
        val request = mapper.toListPipelineEventsRequest("pipeline-501")
        val events = mapper.fromListPipelineEventsResponse(
            ListPipelineEventsResponse.newBuilder()
                .addEvents(
                    PipelineEventInfo.newBuilder()
                        .setPipelineId("pipeline-501")
                        .setEventType("stage_started")
                        .setMessage("probe started")
                        .setCreatedAt("2026-05-22T00:00:00Z")
                        .build()
                )
                .build()
        )

        assertEquals("pipeline-501", request.pipelineId)
        assertEquals(1, events.size)
        assertEquals("stage_started", events.first().eventType)
        assertEquals("probe started", events.first().message)
    }

    @Test
    fun `maps cancel request and response`() {
        val request = mapper.toCancelPipelineRequest("pipeline-501")
        val result = mapper.fromCancelPipelineResponse(
            CancelPipelineResponse.newBuilder()
                .setPipelineId("pipeline-501")
                .setAccepted(true)
                .setStatus("PIPELINE_STATUS_CANCELED")
                .build()
        )

        assertEquals("pipeline-501", request.pipelineId)
        assertTrue(result.accepted)
        assertEquals(MediaPipelineStatus.CANCELED, result.status)
    }

    private fun command(): SubmitMediaPipelineCommand {
        return SubmitMediaPipelineCommand(
            pipelineId = "pipeline-501",
            videoId = 501,
            sourceObject = MediaObjectRef(bucket = "private", key = "videos/501/raw/source.mp4"),
            outputObject = MediaOutputRef(bucket = "public", prefix = "videos/501/"),
            subtitleInputs = listOf(
                ClientSubtitleInput(
                    language = "zh",
                    bucket = "private",
                    key = "videos/501/raw/subtitles/zh.srt",
                    format = "srt",
                )
            ),
            stages = listOf(
                MediaStagePlan(
                    stageId = "pipeline-501-prepare_workspace",
                    stageType = "prepare_workspace",
                    config = mapOf("workdir" to "pipeline-501"),
                )
            ),
        )
    }
}
