package com.meow.media.orchestration.adapter

import com.meow.auth.fixture.AuthTestDataFactory
import com.meow.common.util.TestSql
import com.meow.community.fixture.CommunityTestDataFactory
import com.meow.content.entity.Tutorials
import com.meow.content.entity.VideoTracks
import com.meow.content.entity.Videos
import com.meow.gateway.DataGateway
import com.meow.gateway.internal.mapper.content.MediaPipelinesMapper
import com.meow.gateway.internal.mapper.content.ResourcesMapper
import com.meow.gateway.internal.mapper.content.TutorialsMapper
import com.meow.gateway.internal.mapper.content.VideoTracksMapper
import com.meow.gateway.internal.mapper.content.VideosMapper
import com.meow.media.orchestration.dto.MediaPipelineCreateCommand
import com.meow.media.orchestration.dto.UpsertMediaResourceCommand
import com.meow.media.orchestration.port.CompleteMediaPipelinePortCommand
import com.meow.media.orchestration.port.CompleteMediaTrackPortOutput
import com.meow.resource.dto.StorageObjectHead
import com.meow.resource.service.StorageHeadClient
import java.util.UUID
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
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
class MediaDataGatewayAdapterTest {
    @Autowired private lateinit var dataGateway: DataGateway
    @Autowired private lateinit var authTestDataFactory: AuthTestDataFactory
    @Autowired private lateinit var communityTestDataFactory: CommunityTestDataFactory
    @Autowired private lateinit var tutorialsMapper: TutorialsMapper
    @Autowired private lateinit var videosMapper: VideosMapper
    @Autowired private lateinit var videoTracksMapper: VideoTracksMapper
    @Autowired private lateinit var mediaPipelinesMapper: MediaPipelinesMapper
    @Autowired private lateinit var resourcesMapper: ResourcesMapper

    @Test
    fun dataGatewayBackedPortsShouldReadAndWriteThroughGateway() {
        val ids = seedMedia()
        videoTracksMapper.insert(VideoTracks(videoId = ids.videoId, language = "zh", kind = "SUBTITLE", rawUrl = "/file/private/videos/${ids.videoId}/zh.srt", status = "UPLOADED"))
        val videoPort = DataGatewayMediaVideoPort(dataGateway)
        val trackPort = DataGatewayMediaTrackPort(dataGateway)
        val pipelinePort = DataGatewayMediaPipelinePort(dataGateway)
        val completionPort = DataGatewayMediaPipelineCompletionPort(dataGateway, ExistingObjectHeadClient)
        val resourcePort = DataGatewayMediaResourceRegistryPort(dataGateway)

        pipelinePort.create(
            MediaPipelineCreateCommand(
                pipelineId = "pipeline-adapter",
                videoId = ids.videoId,
                tutorialId = ids.tutorialId,
                sourceUrl = ids.sourceUrl,
                outputPrefixUrl = "/file/public/videos/${ids.videoId}/",
                submittedBy = ids.userId,
                reviewRecordId = null,
            )
        )
        pipelinePort.markQueued("pipeline-adapter")
        videoPort.markProcessing(ids.videoId, "pipeline-adapter")
        trackPort.markProcessing(ids.videoId, listOf("zh"))
        resourcePort.upsertReadyResource(
            UpsertMediaResourceCommand(
                url = "/file/public/videos/${ids.videoId}/hls/master.m3u8",
                resourceType = "HLS_PLAYLIST",
                ownerId = ids.videoId,
                contentType = "application/vnd.apple.mpegurl",
                createdBy = ids.userId,
            )
        )
        completionPort.complete(
            CompleteMediaPipelinePortCommand(
                pipelineId = "pipeline-adapter",
                videoId = ids.videoId,
                playbackUrl = "/file/public/videos/${ids.videoId}/hls/master.m3u8",
                posterUrl = "/file/public/videos/${ids.videoId}/poster/cover.jpg",
                durationMs = 28433,
                width = 1920,
                height = 1080,
                tracks = listOf(CompleteMediaTrackPortOutput("zh", "/file/public/videos/${ids.videoId}/subtitles/zh.vtt")),
                outputResources = listOf(
                    UpsertMediaResourceCommand(
                        url = "/file/public/videos/${ids.videoId}/hls/master.m3u8",
                        resourceType = "HLS_PLAYLIST",
                        ownerId = ids.videoId,
                        contentType = "application/vnd.apple.mpegurl",
                        createdBy = ids.userId,
                    ),
                    UpsertMediaResourceCommand(
                        url = "/file/public/videos/${ids.videoId}/poster/cover.jpg",
                        resourceType = "IMAGE",
                        ownerId = ids.videoId,
                        contentType = "image/jpeg",
                        createdBy = ids.userId,
                    ),
                    UpsertMediaResourceCommand(
                        url = "/file/public/videos/${ids.videoId}/subtitles/zh.vtt",
                        resourceType = "SUBTITLE",
                        ownerId = ids.videoId,
                        contentType = "text/vtt",
                        createdBy = ids.userId,
                    ),
                ),
            )
        )

        assertThat(videoPort.findById(ids.videoId)?.status).isEqualTo("READY")
        assertThat(trackPort.findByVideoId(ids.videoId).single().status).isEqualTo("READY")
        assertThat(pipelinePort.findByPipelineId("pipeline-adapter")?.status).isEqualTo("SUCCEEDED")
        assertThat(resourcesMapper.findByUrl("/file/public/videos/${ids.videoId}/hls/master.m3u8")?.createdBy).isEqualTo(ids.userId)
        assertThat(mediaPipelinesMapper.findByPipelineId("pipeline-adapter")?.submittedBy).isEqualTo(ids.userId)
    }

    @Test
    fun pipelinePortShouldRejectDuplicatePipelineIdAsConflict() {
        val ids = seedMedia()
        val pipelinePort = DataGatewayMediaPipelinePort(dataGateway)
        val command = MediaPipelineCreateCommand(
            pipelineId = "pipeline-adapter-duplicate",
            videoId = ids.videoId,
            tutorialId = ids.tutorialId,
            sourceUrl = ids.sourceUrl,
            outputPrefixUrl = "/file/public/videos/${ids.videoId}/",
            submittedBy = ids.userId,
            reviewRecordId = null,
        )

        pipelinePort.create(command)

        assertThatThrownBy { pipelinePort.create(command) }
            .isInstanceOf(IllegalStateException::class.java)
            .hasMessageContaining("Media pipeline already exists: pipeline-adapter-duplicate")
    }

    private fun seedMedia(): SeedIds {
        val unique = UUID.randomUUID().toString().replace("-", "").take(8)
        val user = authTestDataFactory.createUserWithPassword("media_a_$unique", "Media Adapter", "media_a_$unique@test.com", "123456")
        val community = communityTestDataFactory.createCommunity("Media Adapter $unique", "media-adapter-$unique", user.id!!)
        val tutorial = Tutorials(communityId = community.id!!, authorUserId = user.id!!, title = "Media Adapter Tutorial", status = "DRAFT", reviewStatus = "DRAFT")
        tutorialsMapper.insert(tutorial)
        val sourceUrl = "/file/private/videos/${unique}/source.mp4"
        val video = Videos(
            tutorialId = tutorial.id!!,
            sourceUrl = sourceUrl,
            playbackType = "HLS",
            status = "UPLOADED",
        )
        videosMapper.insert(video)
        return SeedIds(user.id!!, tutorial.id!!, video.id!!, sourceUrl)
    }

    private data class SeedIds(val userId: Long, val tutorialId: Long, val videoId: Long, val sourceUrl: String)

    private object ExistingObjectHeadClient : StorageHeadClient {
        override fun head(url: String): StorageObjectHead = StorageObjectHead(1, "0".repeat(64), "application/octet-stream")
    }
}
