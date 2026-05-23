package com.meow.tutorial.service

import com.meow.auth.fixture.AuthTestDataFactory
import com.meow.common.util.TestSql
import com.meow.community.fixture.CommunityTestDataFactory
import com.meow.content.entity.Tutorials
import com.meow.content.entity.VideoTracks
import com.meow.content.entity.Videos
import com.meow.gateway.internal.mapper.content.TutorialsMapper
import com.meow.gateway.internal.mapper.content.VideoTracksMapper
import com.meow.gateway.internal.mapper.content.VideosMapper
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.jdbc.Sql
import org.springframework.test.context.jdbc.Sql.ExecutionPhase

@SpringBootTest
@ActiveProfiles("test")
@Sql(
    scripts = [TestSql.IDENTITY_SCHEMA, TestSql.CONTENT_SCHEMA, TestSql.RECORD_SCHEMA, TestSql.IDENTITY_CLEANUP, TestSql.CONTENT_CLEANUP, TestSql.RECORD_CLEANUP],
    executionPhase = ExecutionPhase.BEFORE_TEST_METHOD,
)
@Sql(scripts = [TestSql.IDENTITY_CLEANUP, TestSql.CONTENT_CLEANUP, TestSql.RECORD_CLEANUP], executionPhase = ExecutionPhase.AFTER_TEST_METHOD)
class WorkspaceServiceTest {
    @Autowired private lateinit var service: TutorialMediaService
    @Autowired private lateinit var authTestDataFactory: AuthTestDataFactory
    @Autowired private lateinit var communityTestDataFactory: CommunityTestDataFactory
    @Autowired private lateinit var tutorialsMapper: TutorialsMapper
    @Autowired private lateinit var videosMapper: VideosMapper
    @Autowired private lateinit var videoTracksMapper: VideoTracksMapper

    @Test
    fun readyWorkspaceShouldReturnPlaybackPosterAndReadySubtitleOnly() {
        val ids = seedVideo("READY", playbackUrl = null, posterUrl = null)
        val playbackUrl = "/file/public/videos/${ids.videoId}/hls/master.m3u8"
        val posterUrl = "/file/public/videos/${ids.videoId}/poster/cover.jpg"
        videosMapper.markReady(ids.videoId, playbackUrl, posterUrl, java.time.OffsetDateTime.now())
        videoTracksMapper.insert(VideoTracks(videoId = ids.videoId, language = "zh", label = "Chinese", kind = "SUBTITLE", status = "UPLOADED", rawUrl = "/file/private/raw.srt"))
        videoTracksMapper.markSubtitleReady(ids.videoId, "zh", "/file/public/videos/${ids.videoId}/subtitles/zh.vtt", java.time.OffsetDateTime.now())
        videoTracksMapper.insert(VideoTracks(videoId = ids.videoId, language = "en", kind = "CAPTION", status = "READY", vttUrl = "/file/public/videos/${ids.videoId}/subtitles/en.vtt"))

        val workspace = service.getWorkspace(ids.tutorialId)

        assertThat(workspace.video?.status).isEqualTo("READY")
        assertThat(workspace.video?.playbackUrl).isEqualTo(playbackUrl)
        assertThat(workspace.video?.posterUrl).isEqualTo(posterUrl)
        assertThat(workspace.video?.tracks).singleElement().satisfies({
            assertThat(it.kind).isEqualTo("SUBTITLE")
            assertThat(it.url).endsWith("zh.vtt")
        })
        assertThat(workspace.toString()).doesNotContain("sourceUrl").doesNotContain("rawUrl").doesNotContain("raw.srt")
    }

    @Test
    fun nonReadyWorkspaceShouldNotReturnPlaybackUrls() {
        listOf("CREATED", "UPLOADED", "PROCESSING", "FAILED").forEach { status ->
            val ids = seedVideo(status, playbackUrl = "/file/public/videos/$status/hls/master.m3u8", posterUrl = "/file/public/videos/$status/poster/cover.jpg")

            val workspace = service.getWorkspace(ids.tutorialId)

            assertThat(workspace.video?.status).isEqualTo(status)
            assertThat(workspace.video?.playbackUrl).isNull()
            assertThat(workspace.video?.posterUrl).isNull()
            assertThat(workspace.video?.tracks).isEmpty()
        }
    }

    private fun seedVideo(status: String, playbackUrl: String?, posterUrl: String?): SeedIds {
        val unique = System.nanoTime().toString()
        val user = authTestDataFactory.createUserWithPassword("workspace_$unique", "Workspace", "workspace_$unique@test.com", "123456")
        val community = communityTestDataFactory.createCommunity("Workspace $unique", "workspace-$unique", user.id!!)
        val tutorial = Tutorials(communityId = community.id!!, authorUserId = user.id!!, title = "Workspace Tutorial", status = "PUBLISHED", reviewStatus = "APPROVED")
        tutorialsMapper.insert(tutorial)
        val video = Videos(
            tutorialId = tutorial.id!!,
            sourceUrl = "/file/private/videos/$unique/raw/source.mp4",
            playbackUrl = playbackUrl,
            posterUrl = posterUrl,
            status = status,
        )
        videosMapper.insert(video)
        tutorialsMapper.updatePrimaryVideo(tutorial.id!!, video.id!!)
        return SeedIds(tutorial.id!!, video.id!!)
    }

    private data class SeedIds(val tutorialId: Long, val videoId: Long)
}
