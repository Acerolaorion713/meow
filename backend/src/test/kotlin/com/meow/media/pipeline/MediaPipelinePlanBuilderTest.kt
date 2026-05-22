package com.meow.media.pipeline

import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test

class MediaPipelinePlanBuilderTest {

    @Test
    fun `builds default pipeline without subtitles`() {
        val command = builder().build(
            MediaPipelineBuildInput(
                videoId = 501,
                sourceUrl = "/file/private/videos/501/raw/source.mp4",
                outputPrefixUrl = "/file/public/videos/501/",
            )
        )

        assertTrue(command.pipelineId.contains("501"))
        assertEquals("media-video-501-20260522035142-123e4567e89b", command.pipelineId)
        assertEquals("private", command.sourceObject.bucket)
        assertEquals("videos/501/raw/source.mp4", command.sourceObject.key)
        assertFalse(command.sourceObject.key.startsWith("private/"))
        assertEquals("public", command.outputObject.bucket)
        assertEquals("videos/501/", command.outputObject.prefix)
        assertEquals(7, command.stages.size)
        assertFalse(command.stages.any { it.stageType == DefaultStageDagFactory.PARSE_SUBTITLE })

        val verify = command.stage(DefaultStageDagFactory.VERIFY_MEDIA_OUTPUTS)
        assertEquals(
            listOf(
                command.stage(DefaultStageDagFactory.TRANSCODE_HLS_720P).stageId,
                command.stage(DefaultStageDagFactory.EXTRACT_DEFAULT_COVER).stageId,
                command.stage(DefaultStageDagFactory.EXTRACT_TIMELINE_FRAMES).stageId,
            ),
            verify.dependsOn,
        )
        assertEquals(
            listOf(verify.stageId),
            command.stage(DefaultStageDagFactory.PUBLISH_OUTPUTS).dependsOn,
        )
    }

    @Test
    fun `builds pipeline with subtitle parse stages`() {
        val command = builder().build(
            MediaPipelineBuildInput(
                videoId = 501,
                sourceUrl = "/file/private/videos/501/raw/source.mp4",
                outputPrefixUrl = "/file/public/videos/501/",
                subtitles = listOf(
                    MediaSubtitleInput(
                        language = "zh",
                        rawUrl = "/file/private/videos/501/raw/subtitles/zh.srt",
                        format = "srt",
                    )
                ),
            )
        )

        assertEquals("videos/501/", command.outputObject.prefix)
        assertEquals(1, command.subtitleInputs.size)
        assertEquals("zh", command.subtitleInputs.first().language)
        assertEquals("private", command.subtitleInputs.first().bucket)
        assertEquals("videos/501/raw/subtitles/zh.srt", command.subtitleInputs.first().key)
        assertFalse(command.subtitleInputs.first().key.startsWith("private/"))
        assertEquals("srt", command.subtitleInputs.first().format)

        val prepare = command.stage(DefaultStageDagFactory.PREPARE_WORKSPACE)
        val parse = command.stages.single { it.stageType == DefaultStageDagFactory.PARSE_SUBTITLE }
        assertEquals("${command.pipelineId}-parse_subtitle-zh", parse.stageId)
        assertEquals(listOf(prepare.stageId), parse.dependsOn)
        assertEquals("zh", parse.config["subtitle_language"])
        assertTrue(command.stage(DefaultStageDagFactory.VERIFY_MEDIA_OUTPUTS).dependsOn.contains(parse.stageId))
    }

    @Test
    fun `rejects output prefix url outside video namespace`() {
        val error = kotlin.runCatching {
            builder().build(
                MediaPipelineBuildInput(
                    videoId = 501,
                    sourceUrl = "/file/private/videos/501/raw/source.mp4",
                    outputPrefixUrl = "/file/public/videos/502/",
                )
            )
        }.exceptionOrNull()

        assertNotNull(error)
        assertTrue(error is IllegalArgumentException)
    }

    private fun builder(): MediaPipelinePlanBuilder {
        return MediaPipelinePlanBuilder(
            pipelineIdGenerator = PipelineIdGenerator(
                clock = Clock.fixed(Instant.parse("2026-05-22T03:51:42Z"), ZoneOffset.UTC),
                uuidSupplier = { UUID.fromString("123e4567-e89b-12d3-a456-426614174000") },
            )
        )
    }

    private fun com.meow.media.client.dto.SubmitMediaPipelineCommand.stage(stageType: String) =
        stages.single { it.stageType == stageType }
}
