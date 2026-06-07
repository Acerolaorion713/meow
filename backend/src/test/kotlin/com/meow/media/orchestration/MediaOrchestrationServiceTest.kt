package com.meow.media.orchestration

import com.meow.media.client.MediaClient
import com.meow.media.client.dto.CancelMediaPipelineResult
import com.meow.media.client.dto.MediaPipelineEventDto
import com.meow.media.client.dto.MediaPipelineStatusResult
import com.meow.media.client.dto.SubmitMediaPipelineCommand
import com.meow.media.client.dto.SubmitMediaPipelineResult
import com.meow.media.client.exception.MediaClientException
import com.meow.media.orchestration.dto.MediaPipelineCreateCommand
import com.meow.media.orchestration.dto.MediaPipelineSnapshot
import com.meow.media.orchestration.dto.MediaTrackSnapshot
import com.meow.media.orchestration.dto.MediaVideoSnapshot
import com.meow.media.orchestration.dto.UpsertMediaResourceCommand
import com.meow.media.orchestration.port.CompleteMediaPipelinePortCommand
import com.meow.media.orchestration.port.MediaPipelineCompletionPort
import com.meow.media.orchestration.port.MediaPipelinePort
import com.meow.media.orchestration.port.MediaResourceRegistryPort
import com.meow.media.orchestration.port.MediaTrackPort
import com.meow.media.orchestration.port.MediaVideoPort
import com.meow.media.pipeline.MediaPipelinePlanBuilder
import com.meow.media.pipeline.MediaPipelineStatus
import com.meow.media.pipeline.PipelineIdGenerator
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test

class MediaOrchestrationServiceTest {

    @Test
    fun `submitForVideo success creates pipeline and marks video and tracks processing`() {
        val fixture = Fixture()

        val result = fixture.service.submitForVideo(501, submittedBy = 42, reviewRecordId = 77)

        assertEquals("media-video-501-20260522035142-123e4567e89b", result.pipelineId)
        assertEquals("QUEUED", result.status)
        assertEquals(listOf("create:CREATED", "queued"), fixture.pipelinePort.operations)
        assertEquals("PROCESSING", fixture.videoPort.videos.getValue(501).status)
        assertEquals("PROCESSING", fixture.trackPort.tracks.first().status)

        val command = fixture.mediaClient.submittedCommands.single()
        assertEquals("private", command.sourceObject.bucket)
        assertEquals("videos/501/raw/source.mp4", command.sourceObject.key)
        assertEquals("public", command.outputObject.bucket)
        assertEquals("videos/501/", command.outputObject.prefix)
        assertEquals("zh", command.subtitleInputs.single().language)
    }

    @Test
    fun `submitForVideo rejects videos that are not uploaded`() {
        listOf("CREATED", "PROCESSING", "READY", "REPLACED", "DELETED").forEach { status ->
            val fixture = Fixture(videoStatus = status)

            assertFailsWith<IllegalArgumentException> {
                fixture.service.submitForVideo(501, submittedBy = 42)
            }
        }
    }

    @Test
    fun `submitForVideo allows failed video retry when source exists`() {
        val fixture = Fixture(videoStatus = "FAILED")

        val result = fixture.service.submitForVideo(501, submittedBy = 42)

        assertEquals("QUEUED", result.status)
        assertEquals(listOf("create:CREATED", "queued"), fixture.pipelinePort.operations)
        assertEquals("PROCESSING", fixture.videoPort.videos.getValue(501).status)
    }

    @Test
    fun `submitForVideo rejects failed video retry without source`() {
        val fixture = Fixture(videoStatus = "FAILED", sourceUrl = "")

        assertFailsWith<IllegalArgumentException> {
            fixture.service.submitForVideo(501, submittedBy = 42)
        }
    }

    @Test
    fun `submitForVideo marks pipeline failed and keeps video uploaded when client throws`() {
        val fixture = Fixture()
        fixture.mediaClient.submitException = MediaClientException("media unavailable")

        assertFailsWith<MediaClientException> {
            fixture.service.submitForVideo(501, submittedBy = 42)
        }

        val pipeline = fixture.pipelinePort.pipeline()
        assertEquals("FAILED", pipeline.status)
        assertEquals("media unavailable", pipeline.errorMessage)
        assertEquals("UPLOADED", fixture.videoPort.videos.getValue(501).status)
        assertEquals("UPLOADED", fixture.trackPort.tracks.first().status)
    }

    @Test
    fun `local state update failure after successful submit is not treated as submit failure`() {
        val fixture = Fixture()
        fixture.pipelinePort.failOnMarkQueued = RuntimeException("db down")

        assertFailsWith<RuntimeException> {
            fixture.service.submitForVideo(501, submittedBy = 42)
        }

        assertEquals(1, fixture.mediaClient.submittedCommands.size)
        assertFalse(fixture.pipelinePort.operations.contains("failed"))
        assertFalse(fixture.videoPort.operations.contains("keepUploaded"))
        assertEquals("CREATED", fixture.pipelinePort.pipeline().status)
        assertEquals("UPLOADED", fixture.videoPort.videos.getValue(501).status)
    }

    @Test
    fun `syncPipeline running marks pipeline running without ready outputs`() {
        val fixture = Fixture(videoStatus = "PROCESSING", trackStatus = "PROCESSING")
        fixture.pipelinePort.seed()
        fixture.mediaClient.status = MediaPipelineStatus.RUNNING

        val result = fixture.service.syncPipeline("pipeline-501")

        assertEquals("RUNNING", result.status)
        assertEquals("RUNNING", fixture.pipelinePort.pipeline().status)
        assertFalse(fixture.resourcePort.upserts.any())
        assertEquals("PROCESSING", fixture.videoPort.videos.getValue(501).status)
    }

    @Test
    fun `syncPipeline succeeded registers resources and marks video tracks and pipeline ready`() {
        val fixture = Fixture(videoStatus = "PROCESSING", trackStatus = "PROCESSING")
        fixture.pipelinePort.seed()
        fixture.mediaClient.status = MediaPipelineStatus.SUCCEEDED

        val result = fixture.service.syncPipeline("pipeline-501")

        assertEquals("SUCCEEDED", result.status)
        assertEquals("READY", result.videoStatus)
        assertEquals("SUCCEEDED", fixture.pipelinePort.pipeline().status)
        assertEquals("READY", fixture.videoPort.videos.getValue(501).status)
        assertEquals("/file/public/videos/501/hls/master.m3u8", fixture.videoPort.videos.getValue(501).playbackUrl)
        assertEquals("READY", fixture.trackPort.tracks.first().status)
        assertEquals("/file/public/videos/501/subtitles/zh.vtt", fixture.trackPort.tracks.first().vttUrl)
        assertEquals(
            listOf(
                "/file/public/videos/501/hls/master.m3u8",
                "/file/public/videos/501/poster/cover.jpg",
                "/file/public/videos/501/subtitles/zh.vtt",
            ),
            fixture.resourcePort.upserts.map { it.url },
        )
        assertEquals("pipeline-501", fixture.completionPort.commands.single().pipelineId)
        assertEquals(28433, fixture.completionPort.commands.single().durationMs)
        assertEquals(1920, fixture.completionPort.commands.single().width)
        assertEquals(1080, fixture.completionPort.commands.single().height)
        assertFalse(fixture.resourcePort.upserts.any { it.url.endsWith(".ts") })
    }

    @Test
    fun `syncPipeline succeeded without duration marks failed and does not complete`() {
        val fixture = Fixture(videoStatus = "PROCESSING", trackStatus = "PROCESSING")
        fixture.pipelinePort.seed()
        fixture.mediaClient.status = MediaPipelineStatus.SUCCEEDED
        fixture.mediaClient.durationMs = null

        val result = fixture.service.syncPipeline("pipeline-501")

        assertEquals("FAILED", result.status)
        assertEquals("FAILED", result.videoStatus)
        assertEquals("FAILED", fixture.pipelinePort.pipeline().status)
        assertEquals("FAILED", fixture.videoPort.videos.getValue(501).status)
        assertEquals("FAILED", fixture.trackPort.tracks.first().status)
        assertTrue(fixture.completionPort.commands.isEmpty())
        assertTrue(fixture.resourcePort.upserts.isEmpty())
    }

    @Test
    fun `syncPipeline succeeded can register processing tracks`() {
        val fixture = Fixture(videoStatus = "PROCESSING", trackStatus = "PROCESSING")
        fixture.pipelinePort.seed()
        fixture.mediaClient.status = MediaPipelineStatus.SUCCEEDED

        fixture.service.syncPipeline("pipeline-501")

        assertEquals("READY", fixture.trackPort.tracks.first().status)
        assertEquals("/file/public/videos/501/subtitles/zh.vtt", fixture.trackPort.tracks.first().vttUrl)
        assertEquals(
            "/file/public/videos/501/subtitles/zh.vtt",
            fixture.resourcePort.upserts.single { it.resourceType == "SUBTITLE" }.url,
        )
    }

    @Test
    fun `syncPipeline failed marks pipeline video and tracks failed`() {
        val fixture = Fixture(videoStatus = "PROCESSING", trackStatus = "PROCESSING")
        fixture.pipelinePort.seed()
        fixture.mediaClient.status = MediaPipelineStatus.FAILED
        fixture.mediaClient.errorMessage = "transcode failed"

        val result = fixture.service.syncPipeline("pipeline-501")

        assertEquals("FAILED", result.status)
        assertEquals("FAILED", result.videoStatus)
        assertEquals("FAILED", fixture.pipelinePort.pipeline().status)
        assertEquals("transcode failed", fixture.pipelinePort.pipeline().errorMessage)
        assertEquals("FAILED", fixture.videoPort.videos.getValue(501).status)
        assertEquals("FAILED", fixture.trackPort.tracks.first().status)
    }

    @Test
    fun `syncPipeline canceled marks pipeline canceled and video and tracks failed`() {
        val fixture = Fixture(videoStatus = "PROCESSING", trackStatus = "PROCESSING")
        fixture.pipelinePort.seed()
        fixture.mediaClient.status = MediaPipelineStatus.CANCELED

        val result = fixture.service.syncPipeline("pipeline-501")

        assertEquals("CANCELED", result.status)
        assertEquals("FAILED", result.videoStatus)
        assertEquals("CANCELED", fixture.pipelinePort.pipeline().status)
        assertEquals("FAILED", fixture.videoPort.videos.getValue(501).status)
        assertEquals("FAILED", fixture.trackPort.tracks.first().status)
    }

    @Test
    fun `cancelPipeline marks accepted pipeline canceled and video tracks failed`() {
        val fixture = Fixture(videoStatus = "PROCESSING", trackStatus = "PROCESSING")
        fixture.pipelinePort.seed()
        fixture.mediaClient.cancelMessage = "user canceled"

        val result = fixture.service.cancelPipeline("pipeline-501")

        assertEquals(true, result.accepted)
        assertEquals("CANCELED", fixture.pipelinePort.pipeline().status)
        assertEquals("user canceled", fixture.pipelinePort.pipeline().errorMessage)
        assertEquals("FAILED", fixture.videoPort.videos.getValue(501).status)
        assertEquals("FAILED", fixture.trackPort.tracks.first().status)
    }

    private class Fixture(
        videoStatus: String = "UPLOADED",
        trackStatus: String = "UPLOADED",
        sourceUrl: String = "/file/private/videos/501/raw/source.mp4",
    ) {
        val videoPort = FakeVideoPort(videoStatus, sourceUrl)
        val trackPort = FakeTrackPort(trackStatus)
        val pipelinePort = FakePipelinePort()
        val resourcePort = FakeResourceRegistryPort()
        val completionPort = FakePipelineCompletionPort(videoPort, trackPort, pipelinePort, resourcePort)
        val mediaClient = StubMediaClient()
        private val urlFactory = MediaOutputUrlFactory()
        private val registrar = MediaOutputRegistrar(videoPort, trackPort, resourcePort, urlFactory)
        private val planBuilder = MediaPipelinePlanBuilder(
            pipelineIdGenerator = PipelineIdGenerator(
                clock = Clock.fixed(Instant.parse("2026-05-22T03:51:42Z"), ZoneOffset.UTC),
                uuidSupplier = { UUID.fromString("123e4567-e89b-12d3-a456-426614174000") },
            )
        )
        val service = MediaOrchestrationServiceImpl(
            videoPort = videoPort,
            trackPort = trackPort,
            pipelinePort = pipelinePort,
            completionPort = completionPort,
            mediaClient = mediaClient,
            planBuilder = planBuilder,
            outputUrlFactory = urlFactory,
            outputRegistrar = registrar,
        )
    }

    private class FakeVideoPort(status: String, sourceUrl: String) : MediaVideoPort {
        val operations = mutableListOf<String>()
        val videos = mutableMapOf(
            501L to MediaVideoSnapshot(
                videoId = 501,
                tutorialId = 9001,
                sourceUrl = sourceUrl,
                status = status,
            )
        )

        override fun findById(videoId: Long): MediaVideoSnapshot? = videos[videoId]

        override fun markProcessing(videoId: Long, pipelineId: String) {
            operations += "markProcessing"
            videos[videoId] = videos.getValue(videoId).copy(status = "PROCESSING")
        }

        override fun markReady(videoId: Long, playbackUrl: String, posterUrl: String?, durationMs: Long, width: Int?, height: Int?) {
            operations += "markReady"
            videos[videoId] = videos.getValue(videoId).copy(
                status = "READY",
                playbackUrl = playbackUrl,
                posterUrl = posterUrl,
                durationMs = durationMs,
                width = width,
                height = height,
            )
        }

        override fun markFailed(videoId: Long, reason: String?) {
            operations += "markFailed"
            videos[videoId] = videos.getValue(videoId).copy(status = "FAILED")
        }

        override fun keepUploaded(videoId: Long) {
            operations += "keepUploaded"
            videos[videoId] = videos.getValue(videoId).copy(status = "UPLOADED")
        }
    }

    private class FakeTrackPort(status: String) : MediaTrackPort {
        val tracks = mutableListOf(
            MediaTrackSnapshot(
                id = 1,
                videoId = 501,
                language = "zh",
                rawUrl = "/file/private/videos/501/raw/subtitles/zh.srt",
                status = status,
                format = "srt",
            )
        )

        override fun findByVideoId(videoId: Long): List<MediaTrackSnapshot> {
            return tracks.filter { it.videoId == videoId }
        }

        override fun markProcessing(videoId: Long, languages: List<String>) {
            replace(videoId) { track ->
                if (track.language in languages) track.copy(status = "PROCESSING") else track
            }
        }

        override fun markReady(videoId: Long, language: String, vttUrl: String) {
            replace(videoId) { track ->
                if (track.language == language) track.copy(status = "READY", vttUrl = vttUrl) else track
            }
        }

        override fun markFailed(videoId: Long, reason: String?) {
            replace(videoId) { track -> track.copy(status = "FAILED") }
        }

        private fun replace(videoId: Long, transform: (MediaTrackSnapshot) -> MediaTrackSnapshot) {
            tracks.replaceAll { track ->
                if (track.videoId == videoId) transform(track) else track
            }
        }
    }

    private class FakePipelinePort : MediaPipelinePort {
        private val pipelines = mutableMapOf<String, MediaPipelineSnapshot>()
        val operations = mutableListOf<String>()
        var failOnMarkQueued: RuntimeException? = null

        override fun create(command: MediaPipelineCreateCommand) {
            pipelines[command.pipelineId] = MediaPipelineSnapshot(
                pipelineId = command.pipelineId,
                videoId = command.videoId,
                tutorialId = command.tutorialId,
                sourceUrl = command.sourceUrl,
                outputPrefixUrl = command.outputPrefixUrl,
                status = command.status,
                submittedBy = command.submittedBy,
                reviewRecordId = command.reviewRecordId,
                errorMessage = null,
            )
            operations += "create:${command.status}"
        }

        override fun markQueued(pipelineId: String) {
            failOnMarkQueued?.let { throw it }
            update(pipelineId, "QUEUED", null, "queued")
        }
        override fun markRunning(pipelineId: String) = update(pipelineId, "RUNNING", null, "running")
        override fun markSucceeded(pipelineId: String) = update(pipelineId, "SUCCEEDED", null, "succeeded")
        override fun markFailed(pipelineId: String, reason: String?) = update(pipelineId, "FAILED", reason, "failed")
        override fun markCanceled(pipelineId: String, reason: String?) = update(pipelineId, "CANCELED", reason, "canceled")
        override fun findByPipelineId(pipelineId: String): MediaPipelineSnapshot? = pipelines[pipelineId]

        fun seed() {
            pipelines["pipeline-501"] = MediaPipelineSnapshot(
                pipelineId = "pipeline-501",
                videoId = 501,
                tutorialId = 9001,
                sourceUrl = "/file/private/videos/501/raw/source.mp4",
                outputPrefixUrl = "/file/public/videos/501/",
                status = "RUNNING",
                submittedBy = 42,
                reviewRecordId = 77,
                errorMessage = null,
            )
        }

        fun pipeline(): MediaPipelineSnapshot = pipelines.values.single()

        private fun update(pipelineId: String, status: String, reason: String?, operation: String) {
            pipelines[pipelineId] = pipelines.getValue(pipelineId).copy(status = status, errorMessage = reason)
            operations += operation
        }
    }

    private class FakeResourceRegistryPort : MediaResourceRegistryPort {
        val upserts = mutableListOf<UpsertMediaResourceCommand>()

        override fun upsertReadyResource(command: UpsertMediaResourceCommand) {
            upserts += command
        }
    }

    private class FakePipelineCompletionPort(
        private val videoPort: FakeVideoPort,
        private val trackPort: FakeTrackPort,
        private val pipelinePort: FakePipelinePort,
        private val resourcePort: FakeResourceRegistryPort,
    ) : MediaPipelineCompletionPort {
        val commands = mutableListOf<CompleteMediaPipelinePortCommand>()

        override fun complete(command: CompleteMediaPipelinePortCommand) {
            commands += command
            command.outputResources.forEach { resourcePort.upsertReadyResource(it) }
            command.tracks.forEach { track ->
                trackPort.markReady(command.videoId, track.language, track.vttUrl)
            }
            videoPort.markReady(command.videoId, command.playbackUrl, command.posterUrl, command.durationMs, command.width, command.height)
            pipelinePort.markSucceeded(command.pipelineId)
        }
    }

    private class StubMediaClient : MediaClient {
        val submittedCommands = mutableListOf<SubmitMediaPipelineCommand>()
        var submitException: RuntimeException? = null
        var status: MediaPipelineStatus = MediaPipelineStatus.QUEUED
        var errorMessage: String? = null
        var durationMs: Long? = 28433
        var width: Int? = 1920
        var height: Int? = 1080
        var cancelMessage: String? = null

        override fun submitPipeline(command: SubmitMediaPipelineCommand): SubmitMediaPipelineResult {
            submitException?.let { throw it }
            submittedCommands += command
            return SubmitMediaPipelineResult(command.pipelineId, MediaPipelineStatus.QUEUED, accepted = true)
        }

        override fun getPipelineStatus(pipelineId: String): MediaPipelineStatusResult {
            return MediaPipelineStatusResult(
                pipelineId = pipelineId,
                status = status,
                errorMessage = errorMessage,
                durationMs = durationMs,
                width = width,
                height = height,
            )
        }

        override fun listPipelineEvents(pipelineId: String): List<MediaPipelineEventDto> = emptyList()

        override fun cancelPipeline(pipelineId: String): CancelMediaPipelineResult {
            return CancelMediaPipelineResult(
                pipelineId = pipelineId,
                accepted = true,
                status = MediaPipelineStatus.CANCELED,
                message = cancelMessage,
            )
        }
    }
}
