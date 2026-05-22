package com.meow.gateway

import com.meow.auth.fixture.AuthTestDataFactory
import com.meow.common.util.TestSql
import com.meow.community.fixture.CommunityTestDataFactory
import com.meow.content.entity.Tutorials
import com.meow.content.entity.VideoTracks
import com.meow.content.entity.Videos
import com.meow.gateway.internal.mapper.content.MediaPipelinesMapper
import com.meow.gateway.internal.mapper.content.ResourcesMapper
import com.meow.gateway.internal.mapper.content.TutorialsMapper
import com.meow.gateway.internal.mapper.content.VideoTracksMapper
import com.meow.gateway.internal.mapper.content.VideosMapper
import com.meow.gateway.transaction.CompleteMediaPipelineCommand
import com.meow.gateway.transaction.CompleteMediaPipelineResult
import com.meow.gateway.transaction.CompleteMediaTrackOutput
import com.meow.gateway.transaction.CreateMediaPipelineCommand
import com.meow.gateway.transaction.CreateMediaPipelineResult
import com.meow.gateway.transaction.MarkMediaPipelineCanceledCommand
import com.meow.gateway.transaction.MarkMediaPipelineCanceledResult
import com.meow.gateway.transaction.MarkMediaPipelineFailedCommand
import com.meow.gateway.transaction.MarkMediaPipelineFailedResult
import com.meow.gateway.transaction.MarkMediaPipelineQueuedCommand
import com.meow.gateway.transaction.MarkMediaPipelineRunningCommand
import com.meow.gateway.transaction.MarkVideoMediaProcessingCommand
import com.meow.gateway.transaction.MarkVideoMediaProcessingResult
import com.meow.gateway.transaction.UpsertMediaOutputResourceCommand
import com.meow.gateway.transaction.completeMediaPipeline
import com.meow.gateway.transaction.createMediaPipeline
import com.meow.gateway.transaction.markMediaPipelineCanceled
import com.meow.gateway.transaction.markMediaPipelineFailed
import com.meow.gateway.transaction.markMediaPipelineQueued
import com.meow.gateway.transaction.markMediaPipelineRunning
import com.meow.gateway.transaction.markVideoMediaProcessing
import java.util.UUID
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
class MediaDataGatewayTransactionTest {
    @Autowired private lateinit var dataGateway: DataGateway
    @Autowired private lateinit var authTestDataFactory: AuthTestDataFactory
    @Autowired private lateinit var communityTestDataFactory: CommunityTestDataFactory
    @Autowired private lateinit var tutorialsMapper: TutorialsMapper
    @Autowired private lateinit var videosMapper: VideosMapper
    @Autowired private lateinit var videoTracksMapper: VideoTracksMapper
    @Autowired private lateinit var mediaPipelinesMapper: MediaPipelinesMapper
    @Autowired private lateinit var resourcesMapper: ResourcesMapper

    @Test
    fun createMediaPipelineShouldValidateVideoStateAndDuplicates() {
        val uploaded = seedMedia(videoStatus = "UPLOADED")
        val created = seedMedia(videoStatus = "CREATED")

        val first = dataGateway.transaction.createMediaPipeline(createCommand(uploaded, "pipeline-create"))
        val duplicate = dataGateway.transaction.createMediaPipeline(createCommand(uploaded, "pipeline-create"))
        val invalid = dataGateway.transaction.createMediaPipeline(createCommand(created, "pipeline-invalid"))

        assertThat(first).isEqualTo(CreateMediaPipelineResult.Created)
        assertThat(duplicate).isEqualTo(CreateMediaPipelineResult.AlreadyExists)
        assertThat(invalid).isEqualTo(CreateMediaPipelineResult.InvalidVideoState)
    }

    @Test
    fun markVideoMediaProcessingShouldUpdateVideoAndUploadedTracks() {
        val ids = seedMedia(videoStatus = "UPLOADED")
        videoTracksMapper.insert(VideoTracks(videoId = ids.videoId, language = "zh", kind = "SUBTITLE", rawUrl = "/file/private/videos/${ids.videoId}/zh.srt", status = "UPLOADED"))
        videoTracksMapper.insert(VideoTracks(videoId = ids.videoId, language = "en", kind = "SUBTITLE", rawUrl = "/file/private/videos/${ids.videoId}/en.srt", status = "READY"))

        val result = dataGateway.transaction.markVideoMediaProcessing(
            MarkVideoMediaProcessingCommand(ids.videoId, "pipeline-processing", listOf("zh", "en"))
        )

        assertThat(result).isEqualTo(MarkVideoMediaProcessingResult.Succeeded)
        assertThat(videosMapper.findById(ids.videoId)?.status).isEqualTo("PROCESSING")
        assertThat(videoTracksMapper.listByVideoId(ids.videoId).associate { it.language to it.status })
            .containsEntry("zh", "PROCESSING")
            .containsEntry("en", "READY")
    }

    @Test
    fun completeMediaPipelineShouldUpsertOutputsAndMarkReadyAndSucceeded() {
        val ids = seedMedia(videoStatus = "UPLOADED")
        videoTracksMapper.insert(VideoTracks(videoId = ids.videoId, language = "zh", kind = "SUBTITLE", rawUrl = "/file/private/videos/${ids.videoId}/zh.srt", status = "PROCESSING"))
        dataGateway.transaction.createMediaPipeline(createCommand(ids, "pipeline-complete"))
        dataGateway.transaction.markMediaPipelineQueued(MarkMediaPipelineQueuedCommand("pipeline-complete"))
        dataGateway.transaction.markMediaPipelineRunning(MarkMediaPipelineRunningCommand("pipeline-complete"))

        val result = dataGateway.transaction.completeMediaPipeline(
            CompleteMediaPipelineCommand(
                pipelineId = "pipeline-complete",
                videoId = ids.videoId,
                playbackUrl = "/file/public/videos/${ids.videoId}/hls/master.m3u8",
                posterUrl = "/file/public/videos/${ids.videoId}/poster/cover.jpg",
                tracks = listOf(CompleteMediaTrackOutput("zh", "/file/public/videos/${ids.videoId}/subtitles/zh.vtt")),
                outputResources = listOf(
                    UpsertMediaOutputResourceCommand("/file/public/videos/${ids.videoId}/hls/master.m3u8", "HLS_PLAYLIST", ownerId = ids.videoId, contentType = "application/vnd.apple.mpegurl", createdBy = ids.userId),
                    UpsertMediaOutputResourceCommand("/file/public/videos/${ids.videoId}/poster/cover.jpg", "IMAGE", ownerId = ids.videoId, contentType = "image/jpeg", createdBy = ids.userId),
                    UpsertMediaOutputResourceCommand("/file/public/videos/${ids.videoId}/subtitles/zh.vtt", "SUBTITLE", ownerId = ids.videoId, contentType = "text/vtt", createdBy = ids.userId),
                ),
            )
        )

        assertThat(result).isEqualTo(CompleteMediaPipelineResult.Succeeded)
        assertThat(videosMapper.findById(ids.videoId)?.status).isEqualTo("READY")
        assertThat(videosMapper.findById(ids.videoId)?.playbackUrl).endsWith("master.m3u8")
        assertThat(videoTracksMapper.listByVideoId(ids.videoId).single().status).isEqualTo("READY")
        assertThat(mediaPipelinesMapper.findByPipelineId("pipeline-complete")?.status).isEqualTo("SUCCEEDED")
        assertThat(resourcesMapper.findByUrl("/file/public/videos/${ids.videoId}/hls/master.m3u8")?.createdBy).isEqualTo(ids.userId)
        assertThat(resourcesMapper.findByUrl("/file/public/videos/${ids.videoId}/hls/00001.ts")).isNull()
    }

    @Test
    fun markFailedAndCanceledShouldSetTerminalStateDetails() {
        val failedIds = seedMedia(videoStatus = "UPLOADED")
        val canceledIds = seedMedia(videoStatus = "UPLOADED")
        dataGateway.transaction.createMediaPipeline(createCommand(failedIds, "pipeline-failed"))
        dataGateway.transaction.createMediaPipeline(createCommand(canceledIds, "pipeline-canceled"))

        val failed = dataGateway.transaction.markMediaPipelineFailed(MarkMediaPipelineFailedCommand("pipeline-failed", "transcode failed"))
        val canceled = dataGateway.transaction.markMediaPipelineCanceled(MarkMediaPipelineCanceledCommand("pipeline-canceled", "user canceled"))

        assertThat(failed).isEqualTo(MarkMediaPipelineFailedResult.Succeeded)
        assertThat(canceled).isEqualTo(MarkMediaPipelineCanceledResult.Succeeded)
        val failedPipeline = mediaPipelinesMapper.findByPipelineId("pipeline-failed")
        val canceledPipeline = mediaPipelinesMapper.findByPipelineId("pipeline-canceled")
        assertThat(failedPipeline?.status).isEqualTo("FAILED")
        assertThat(failedPipeline?.completedAt).isNotNull
        assertThat(failedPipeline?.errorMessage).isEqualTo("transcode failed")
        assertThat(canceledPipeline?.status).isEqualTo("CANCELED")
        assertThat(canceledPipeline?.completedAt).isNotNull
        assertThat(canceledPipeline?.errorMessage).isEqualTo("user canceled")
    }

    private fun createCommand(ids: SeedIds, pipelineId: String) = CreateMediaPipelineCommand(
        pipelineId = pipelineId,
        tutorialId = ids.tutorialId,
        videoId = ids.videoId,
        sourceUrl = "/file/private/videos/${ids.videoId}/source.mp4",
        outputPrefixUrl = "/file/public/videos/${ids.videoId}/",
        submittedBy = ids.userId,
        reviewRecordId = null,
    )

    private fun seedMedia(videoStatus: String): SeedIds {
        val unique = UUID.randomUUID().toString().replace("-", "").take(8)
        val user = authTestDataFactory.createUserWithPassword("media_t_$unique", "Media Tx", "media_t_$unique@test.com", "123456")
        val community = communityTestDataFactory.createCommunity("Media Tx $unique", "media-tx-$unique", user.id!!)
        val tutorial = Tutorials(communityId = community.id!!, authorUserId = user.id!!, title = "Media Tx Tutorial", status = "DRAFT", reviewStatus = "DRAFT")
        tutorialsMapper.insert(tutorial)
        val video = Videos(
            tutorialId = tutorial.id!!,
            sourceUrl = "/file/private/videos/${unique}/source.mp4",
            playbackType = "HLS",
            status = videoStatus,
        )
        videosMapper.insert(video)
        return SeedIds(user.id!!, tutorial.id!!, video.id!!)
    }

    private data class SeedIds(val userId: Long, val tutorialId: Long, val videoId: Long)
}
