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

class MediaProtoCodecTest {

    private val mapper = MediaProtoCodec()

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
                .build(),
            expectedPipelineId = "pipeline-501",
        )

        assertEquals("pipeline-501", result.pipelineId)
        assertEquals(MediaPipelineStatus.QUEUED, result.status)
        assertTrue(result.accepted)
    }

    @Test
    fun `submit response pipeline id mismatch throws`() {
        assertFailsWith<MediaClientException> {
            mapper.fromSubmitPipelineResponse(
                SubmitPipelineResponse.newBuilder()
                    .setPipelineId("pipeline-502")
                    .setStatus("PIPELINE_STATUS_QUEUED")
                    .build(),
                expectedPipelineId = "pipeline-501",
            )
        }
    }

    @Test
    fun `blank submit response pipeline id throws`() {
        assertFailsWith<MediaClientException> {
            mapper.fromSubmitPipelineResponse(
                SubmitPipelineResponse.newBuilder()
                    .setStatus("PIPELINE_STATUS_QUEUED")
                    .build()
            )
        }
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
                .setErrorMessage("transcode retrying")
                .setCreatedAt("2026-05-22T00:00:00Z")
                .setUpdatedAt("2026-05-22T00:01:00Z")
                .setStartedAt("2026-05-22T00:00:30Z")
                .setFinishedAt("2026-05-22T00:02:00Z")
                .setDurationMs(28433)
                .setWidth(1920)
                .setHeight(1080)
                .addStages(
                    PipelineStageInfo.newBuilder()
                        .setStageId("pipeline-501-probe_source")
                        .setStageType("probe_source")
                        .setStatus("STAGE_STATUS_RUNNING")
                        .setErrorMessage("probing")
                        .setAttemptCount(2)
                        .setCreatedAt("2026-05-22T00:00:01Z")
                        .setUpdatedAt("2026-05-22T00:00:02Z")
                        .setStartedAt("2026-05-22T00:00:03Z")
                        .setFinishedAt("2026-05-22T00:00:04Z")
                        .build()
                )
                .build(),
            expectedPipelineId = "pipeline-501",
        )

        assertEquals("pipeline-501", request.pipelineId)
        assertEquals(MediaPipelineStatus.RUNNING, result.status)
        assertEquals("transcode retrying", result.errorMessage)
        assertEquals("2026-05-22T00:00:00Z", result.createdAt)
        assertEquals("2026-05-22T00:01:00Z", result.updatedAt)
        assertEquals("2026-05-22T00:00:30Z", result.startedAt)
        assertEquals("2026-05-22T00:02:00Z", result.finishedAt)
        assertEquals(28433, result.durationMs)
        assertEquals(1920, result.width)
        assertEquals(1080, result.height)
        assertEquals("pipeline-501-probe_source", result.stages.first().stageId)
        assertEquals("probe_source", result.stages.first().stageType)
        assertEquals("STAGE_STATUS_RUNNING", result.stages.first().status)
        assertEquals("probing", result.stages.first().errorMessage)
        assertEquals(2, result.stages.first().attemptCount)
        assertEquals("2026-05-22T00:00:01Z", result.stages.first().createdAt)
        assertEquals("2026-05-22T00:00:02Z", result.stages.first().updatedAt)
        assertEquals("2026-05-22T00:00:03Z", result.stages.first().startedAt)
        assertEquals("2026-05-22T00:00:04Z", result.stages.first().finishedAt)
    }

    @Test
    fun `get status response pipeline id mismatch throws`() {
        assertFailsWith<MediaClientException> {
            mapper.fromGetPipelineStatusResponse(
                GetPipelineStatusResponse.newBuilder()
                    .setPipelineId("pipeline-502")
                    .setStatus("PIPELINE_STATUS_RUNNING")
                    .build(),
                expectedPipelineId = "pipeline-501",
            )
        }
    }

    @Test
    fun `maps list events request and response`() {
        val request = mapper.toListPipelineEventsRequest("pipeline-501")
        val events = mapper.fromListPipelineEventsResponse(
            ListPipelineEventsResponse.newBuilder()
                .addEvents(
                    PipelineEventInfo.newBuilder()
                        .setEventId("event-1")
                        .setPipelineId("pipeline-501")
                        .setStageId("pipeline-501-probe_source")
                        .setEventType("stage_started")
                        .setMessage("probe started")
                        .setProgress(20)
                        .setCreatedAt("2026-05-22T00:00:00Z")
                        .build()
                )
                .build(),
            expectedPipelineId = "pipeline-501",
        )

        assertEquals("pipeline-501", request.pipelineId)
        assertEquals(1, events.size)
        assertEquals("event-1", events.first().eventId)
        assertEquals("pipeline-501-probe_source", events.first().stageId)
        assertEquals("stage_started", events.first().eventType)
        assertEquals("probe started", events.first().message)
        assertEquals(20, events.first().progress)
        assertEquals("2026-05-22T00:00:00Z", events.first().createdAt)
    }

    @Test
    fun `list events response pipeline id mismatch throws`() {
        assertFailsWith<MediaClientException> {
            mapper.fromListPipelineEventsResponse(
                ListPipelineEventsResponse.newBuilder()
                    .addEvents(
                        PipelineEventInfo.newBuilder()
                            .setEventId("event-1")
                            .setPipelineId("pipeline-502")
                            .setEventType("stage_started")
                            .setMessage("probe started")
                            .build()
                    )
                    .build(),
                expectedPipelineId = "pipeline-501",
            )
        }
    }

    @Test
    fun `maps cancel request and response`() {
        val request = mapper.toCancelPipelineRequest("pipeline-501")
        val result = mapper.fromCancelPipelineResponse(
            CancelPipelineResponse.newBuilder()
                .setPipelineId("pipeline-501")
                .setAccepted(true)
                .setStatus("PIPELINE_STATUS_CANCELED")
                .setMessage("cancel accepted")
                .build(),
            expectedPipelineId = "pipeline-501",
        )

        assertEquals("pipeline-501", request.pipelineId)
        assertTrue(result.accepted)
        assertEquals(MediaPipelineStatus.CANCELED, result.status)
        assertEquals("cancel accepted", result.message)
    }

    @Test
    fun `cancel response pipeline id mismatch throws`() {
        assertFailsWith<MediaClientException> {
            mapper.fromCancelPipelineResponse(
                CancelPipelineResponse.newBuilder()
                    .setPipelineId("pipeline-502")
                    .setAccepted(true)
                    .setStatus("PIPELINE_STATUS_CANCELED")
                    .build(),
                expectedPipelineId = "pipeline-501",
            )
        }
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
