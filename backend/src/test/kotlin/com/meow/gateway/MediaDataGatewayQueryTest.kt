package com.meow.gateway

import com.meow.auth.fixture.AuthTestDataFactory
import com.meow.common.util.TestSql
import com.meow.community.fixture.CommunityTestDataFactory
import com.meow.content.entity.MediaPipelines
import com.meow.content.entity.Tutorials
import com.meow.content.entity.VideoTracks
import com.meow.content.entity.Videos
import com.meow.gateway.internal.mapper.content.MediaPipelinesMapper
import com.meow.gateway.internal.mapper.content.TutorialsMapper
import com.meow.gateway.internal.mapper.content.VideoTracksMapper
import com.meow.gateway.internal.mapper.content.VideosMapper
import com.meow.gateway.query.FindMediaPipelineQuery
import com.meow.gateway.query.FindMediaVideoQuery
import com.meow.gateway.query.ListActiveMediaPipelinesQuery
import com.meow.gateway.query.ListMediaTracksQuery
import com.meow.gateway.query.findMediaPipeline
import com.meow.gateway.query.findMediaVideo
import com.meow.gateway.query.listActiveMediaPipelines
import com.meow.gateway.query.listMediaTracks
import java.time.OffsetDateTime
import java.util.UUID
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.jdbc.core.JdbcTemplate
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
class MediaDataGatewayQueryTest {
    @Autowired private lateinit var dataGateway: DataGateway
    @Autowired private lateinit var authTestDataFactory: AuthTestDataFactory
    @Autowired private lateinit var communityTestDataFactory: CommunityTestDataFactory
    @Autowired private lateinit var tutorialsMapper: TutorialsMapper
    @Autowired private lateinit var videosMapper: VideosMapper
    @Autowired private lateinit var videoTracksMapper: VideoTracksMapper
    @Autowired private lateinit var mediaPipelinesMapper: MediaPipelinesMapper
    @Autowired @Qualifier("contentJdbcTemplate") private lateinit var contentJdbcTemplate: JdbcTemplate

    @Test
    fun mediaQueriesShouldReturnVideoTracksAndPipelineSnapshots() {
        val ids = seedMedia(status = "UPLOADED")
        val unique = UUID.randomUUID().toString().replace("-", "").take(8)
        val pipelineId = "pipeline-query-$unique"
        videoTracksMapper.insert(VideoTracks(videoId = ids.videoId, language = "en", kind = "SUBTITLE", rawUrl = "/file/private/videos/${ids.videoId}/sub/en.srt", status = "PROCESSING"))
        videoTracksMapper.insert(VideoTracks(videoId = ids.videoId, language = "zh", kind = "SUBTITLE", isDefault = true, rawUrl = "/file/private/videos/${ids.videoId}/sub/zh.srt", status = "UPLOADED"))
        mediaPipelinesMapper.insert(
            MediaPipelines(
                pipelineId = pipelineId,
                tutorialId = ids.tutorialId,
                videoId = ids.videoId,
                sourceUrl = "/file/private/videos/${ids.videoId}/source.mp4",
                outputPrefixUrl = "/file/public/videos/${ids.videoId}/",
                status = "QUEUED",
                submittedBy = ids.userId,
            )
        )

        val video = dataGateway.query.findMediaVideo(FindMediaVideoQuery(ids.videoId))
        val tracks = dataGateway.query.listMediaTracks(ListMediaTracksQuery(ids.videoId))
        val pipeline = dataGateway.query.findMediaPipeline(FindMediaPipelineQuery(pipelineId))

        assertThat(video?.sourceUrl).endsWith("/source.mp4")
        assertThat(video?.status).isEqualTo("UPLOADED")
        assertThat(tracks.map { it.language }).containsExactly("zh", "en")
        assertThat(tracks.map { it.status }).containsExactly("UPLOADED", "PROCESSING")
        assertThat(pipeline?.videoId).isEqualTo(ids.videoId)
        assertThat(pipeline?.submittedBy).isEqualTo(ids.userId)
    }

    @Test
    fun activeMediaPipelineQueryShouldFilterSortAndClampLimit() {
        val ids = seedMedia(status = "UPLOADED")
        val unique = UUID.randomUUID().toString().replace("-", "").take(8)
        val queuedPipelineId = "pipeline-queued-$unique"
        val createdPipelineId = "pipeline-created-$unique"
        val runningPipelineId = "pipeline-running-$unique"
        val succeededPipelineId = "pipeline-succeeded-$unique"
        val failedPipelineId = "pipeline-failed-$unique"
        val canceledPipelineId = "pipeline-canceled-$unique"
        val baseTime = OffsetDateTime.parse("2026-05-22T00:00:00Z")
        insertPipeline(ids, seedVideo(ids, "UPLOADED", sortOrder = 1), queuedPipelineId, "QUEUED", baseTime)
        insertPipeline(ids, seedVideo(ids, "UPLOADED", sortOrder = 2), createdPipelineId, "CREATED", baseTime.plusSeconds(1))
        insertPipeline(ids, seedVideo(ids, "UPLOADED", sortOrder = 3), runningPipelineId, "RUNNING", baseTime.plusMinutes(1))
        insertPipeline(ids, seedVideo(ids, "READY", sortOrder = 4), succeededPipelineId, "SUCCEEDED", baseTime.minusMinutes(5))
        insertPipeline(ids, seedVideo(ids, "FAILED", sortOrder = 5), failedPipelineId, "FAILED", baseTime.minusMinutes(5))
        insertPipeline(ids, seedVideo(ids, "FAILED", sortOrder = 6), canceledPipelineId, "CANCELED", baseTime.minusMinutes(5))

        val active = dataGateway.query.listActiveMediaPipelines(ListActiveMediaPipelinesQuery(limit = 50))
        val limited = dataGateway.query.listActiveMediaPipelines(ListActiveMediaPipelinesQuery(limit = 2))
        val clampedLow = dataGateway.query.listActiveMediaPipelines(ListActiveMediaPipelinesQuery(limit = 0))
        val clampedHigh = dataGateway.query.listActiveMediaPipelines(ListActiveMediaPipelinesQuery(limit = 999))

        assertThat(active.map { it.pipelineId }.take(3)).containsExactly(queuedPipelineId, createdPipelineId, runningPipelineId)
        assertThat(active.map { it.status }).containsOnly("CREATED", "QUEUED", "RUNNING")
        assertThat(active.map { it.pipelineId }).doesNotContain(succeededPipelineId, failedPipelineId, canceledPipelineId)
        assertThat(limited.map { it.pipelineId }).containsExactly(queuedPipelineId, createdPipelineId)
        assertThat(clampedLow).hasSize(1)
        assertThat(clampedLow.first().pipelineId).isEqualTo(queuedPipelineId)
        assertThat(clampedHigh).hasSizeLessThanOrEqualTo(200)
        assertThat(clampedHigh.map { it.pipelineId }).contains(queuedPipelineId, createdPipelineId, runningPipelineId)
        assertThat(clampedHigh.map { it.pipelineId }).doesNotContain(succeededPipelineId, failedPipelineId, canceledPipelineId)
    }

    private fun insertPipeline(ids: SeedIds, videoId: Long, pipelineId: String, status: String, updatedAt: OffsetDateTime) {
        mediaPipelinesMapper.insert(
            MediaPipelines(
                pipelineId = pipelineId,
                tutorialId = ids.tutorialId,
                videoId = videoId,
                sourceUrl = "/file/private/videos/$videoId/source.mp4",
                outputPrefixUrl = "/file/public/videos/$videoId/",
                status = status,
                submittedBy = ids.userId,
            )
        )
        contentJdbcTemplate.update("UPDATE media_pipelines SET updated_at = ? WHERE pipeline_id = ?", updatedAt, pipelineId)
    }

    private fun seedMedia(status: String): SeedIds {
        val unique = UUID.randomUUID().toString().replace("-", "").take(8)
        val user = authTestDataFactory.createUserWithPassword("media_q_$unique", "Media Query", "media_q_$unique@test.com", "123456")
        val community = communityTestDataFactory.createCommunity("Media Query $unique", "media-query-$unique", user.id!!)
        val tutorial = Tutorials(communityId = community.id!!, authorUserId = user.id!!, title = "Media Query Tutorial", status = "DRAFT", reviewStatus = "DRAFT")
        tutorialsMapper.insert(tutorial)
        val video = Videos(
            tutorialId = tutorial.id!!,
            sourceUrl = "/file/private/videos/query-$unique/source.mp4",
            playbackType = "HLS",
            status = status,
        )
        videosMapper.insert(video)
        return SeedIds(user.id!!, tutorial.id!!, video.id!!)
    }

    private fun seedVideo(ids: SeedIds, status: String, sortOrder: Int): Long {
        val unique = UUID.randomUUID().toString().replace("-", "").take(8)
        val video = Videos(
            tutorialId = ids.tutorialId,
            sortOrder = sortOrder,
            sourceUrl = "/file/private/videos/query-$unique/source.mp4",
            playbackType = "HLS",
            status = status,
        )
        videosMapper.insert(video)
        return video.id!!
    }

    private data class SeedIds(val userId: Long, val tutorialId: Long, val videoId: Long)
}
