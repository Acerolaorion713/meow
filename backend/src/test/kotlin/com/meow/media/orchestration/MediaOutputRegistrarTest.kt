package com.meow.media.orchestration

import com.meow.media.orchestration.dto.MediaTrackSnapshot
import com.meow.media.orchestration.dto.MediaVideoSnapshot
import com.meow.media.orchestration.dto.UpsertMediaResourceCommand
import com.meow.media.orchestration.port.MediaResourceRegistryPort
import com.meow.media.orchestration.port.MediaTrackPort
import com.meow.media.orchestration.port.MediaVideoPort
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import org.junit.jupiter.api.Test

class MediaOutputRegistrarTest {

    @Test
    fun `registers playback poster and vtt outputs without hls segments`() {
        val videoPort = FakeVideoPort()
        val trackPort = FakeTrackPort()
        val resourcePort = FakeResourceRegistryPort()
        val registrar = MediaOutputRegistrar(videoPort, trackPort, resourcePort)

        registrar.registerSucceededOutputs(
            video = video(),
            tracks = listOf(track("zh"), track("en")),
            createdBy = 42,
        )

        assertEquals(
            listOf(
                "/file/public/videos/501/hls/master.m3u8",
                "/file/public/videos/501/poster/cover.jpg",
                "/file/public/videos/501/subtitles/zh.vtt",
                "/file/public/videos/501/subtitles/en.vtt",
            ),
            resourcePort.upserts.map { it.url },
        )
        assertEquals(
            listOf("HLS_PLAYLIST", "IMAGE", "SUBTITLE", "SUBTITLE"),
            resourcePort.upserts.map { it.resourceType },
        )
        assertEquals(
            listOf("application/vnd.apple.mpegurl", "image/jpeg", "text/vtt", "text/vtt"),
            resourcePort.upserts.map { it.contentType },
        )
        assertFalse(resourcePort.upserts.any { it.url.endsWith(".ts") })
        assertEquals("/file/public/videos/501/hls/master.m3u8", videoPort.readyPlaybackUrl)
        assertEquals("/file/public/videos/501/poster/cover.jpg", videoPort.readyPosterUrl)
        assertEquals(28433, videoPort.readyDurationMs)
        assertEquals(
            mapOf(
                "zh" to "/file/public/videos/501/subtitles/zh.vtt",
                "en" to "/file/public/videos/501/subtitles/en.vtt",
            ),
            trackPort.readyTracks,
        )
    }

    @Test
    fun `registerSucceededOutputs rejects track from another video`() {
        val registrar = MediaOutputRegistrar(
            videoPort = FakeVideoPort(),
            trackPort = FakeTrackPort(),
            resourceRegistryPort = FakeResourceRegistryPort(),
        )

        assertFailsWith<IllegalArgumentException> {
            registrar.registerSucceededOutputs(
                video = video(),
                tracks = listOf(track("zh", videoId = 502)),
                createdBy = 42,
            )
        }
    }

    private fun video() = MediaVideoSnapshot(
        videoId = 501,
        tutorialId = 9001,
        sourceUrl = "/file/private/videos/501/raw/source.mp4",
        durationMs = 28433,
        width = 1920,
        height = 1080,
        status = "PROCESSING",
    )

    private fun track(language: String, videoId: Long = 501) = MediaTrackSnapshot(
        id = null,
        videoId = videoId,
        language = language,
        rawUrl = "/file/private/videos/$videoId/raw/subtitles/$language.srt",
        status = "PROCESSING",
        format = "srt",
    )

    private class FakeVideoPort : MediaVideoPort {
        var readyPlaybackUrl: String? = null
        var readyPosterUrl: String? = null
        var readyDurationMs: Long? = null

        override fun findById(videoId: Long): MediaVideoSnapshot? = null
        override fun markProcessing(videoId: Long, pipelineId: String) = Unit
        override fun markReady(videoId: Long, playbackUrl: String, posterUrl: String?, durationMs: Long, width: Int?, height: Int?) {
            readyPlaybackUrl = playbackUrl
            readyPosterUrl = posterUrl
            readyDurationMs = durationMs
        }
        override fun markFailed(videoId: Long, reason: String?) = Unit
        override fun keepUploaded(videoId: Long) = Unit
    }

    private class FakeTrackPort : MediaTrackPort {
        val readyTracks = linkedMapOf<String, String>()

        override fun findByVideoId(videoId: Long): List<MediaTrackSnapshot> = emptyList()
        override fun markProcessing(videoId: Long, languages: List<String>) = Unit
        override fun markReady(videoId: Long, language: String, vttUrl: String) {
            readyTracks[language] = vttUrl
        }
        override fun markFailed(videoId: Long, reason: String?) = Unit
    }

    private class FakeResourceRegistryPort : MediaResourceRegistryPort {
        val upserts = mutableListOf<UpsertMediaResourceCommand>()

        override fun upsertReadyResource(command: UpsertMediaResourceCommand) {
            upserts += command
        }
    }
}
