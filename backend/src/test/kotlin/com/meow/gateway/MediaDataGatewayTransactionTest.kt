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
import com.meow.gateway.transaction.MarkMediaTracksProcessingCommand
import com.meow.gateway.transaction.MarkMediaTracksProcessingResult
import com.meow.gateway.transaction.MarkVideoMediaProcessingCommand
import com.meow.gateway.transaction.MarkVideoMediaProcessingResult
import com.meow.gateway.transaction.UpsertMediaOutputResourceCommand
import com.meow.gateway.transaction.completeMediaPipeline
import com.meow.gateway.transaction.createMediaPipeline
import com.meow.gateway.transaction.markMediaPipelineCanceled
import com.meow.gateway.transaction.markMediaPipelineFailed
import com.meow.gateway.transaction.markMediaPipelineQueued
import com.meow.gateway.transaction.markMediaPipelineRunning
import com.meow.gateway.transaction.markMediaTracksProcessing
import com.meow.gateway.transaction.markVideoMediaProcessing
import java.time.OffsetDateTime
import java.util.UUID
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.boot.test.context.SpringBootTest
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
class MediaDataGatewayTransactionTest {
    @Autowired private lateinit var dataGateway: DataGateway
    @Autowired private lateinit var authTestDataFactory: AuthTestDataFactory
    @Autowired private lateinit var communityTestDataFactory: CommunityTestDataFactory
    @Autowired private lateinit var tutorialsMapper: TutorialsMapper
    @Autowired private lateinit var videosMapper: VideosMapper
    @Autowired private lateinit var videoTracksMapper: VideoTracksMapper
    @Autowired private lateinit var mediaPipelinesMapper: MediaPipelinesMapper
    @Autowired private lateinit var resourcesMapper: ResourcesMapper
    @Autowired @Qualifier("contentJdbcTemplate") private lateinit var contentJdbc: JdbcTemplate

    @Test
    fun createMediaPipelineShouldValidateVideoStateAndDuplicates() {
        val uploaded = seedMedia(videoStatus = "UPLOADED")
        val failed = seedMedia(videoStatus = "FAILED")
        val created = seedMedia(videoStatus = "CREATED")

        val first = dataGateway.transaction.createMediaPipeline(createCommand(uploaded, "pipeline-create"))
        val retry = dataGateway.transaction.createMediaPipeline(createCommand(failed, "pipeline-retry-failed"))
        val duplicate = dataGateway.transaction.createMediaPipeline(createCommand(uploaded, "pipeline-create"))
        val invalid = dataGateway.transaction.createMediaPipeline(createCommand(created, "pipeline-invalid"))

        assertThat(first).isEqualTo(CreateMediaPipelineResult.Created)
        assertThat(retry).isEqualTo(CreateMediaPipelineResult.Created)
        assertThat(duplicate).isEqualTo(CreateMediaPipelineResult.AlreadyExists)
        assertThat(invalid).isEqualTo(CreateMediaPipelineResult.InvalidVideoState)
    }

    @Test
    fun createMediaPipelineShouldRejectSecondActivePipelineForSameVideo() {
        listOf("CREATED", "QUEUED", "RUNNING").forEach { activeStatus ->
            val ids = seedMedia(videoStatus = "UPLOADED")
            val pipelineId = "pipeline-active-${activeStatus.lowercase()}-${ids.videoId}"
            assertThat(dataGateway.transaction.createMediaPipeline(createCommand(ids, pipelineId)))
                .isEqualTo(CreateMediaPipelineResult.Created)
            when (activeStatus) {
                "QUEUED" -> dataGateway.transaction.markMediaPipelineQueued(MarkMediaPipelineQueuedCommand(pipelineId))
                "RUNNING" -> {
                    dataGateway.transaction.markMediaPipelineQueued(MarkMediaPipelineQueuedCommand(pipelineId))
                    dataGateway.transaction.markMediaPipelineRunning(MarkMediaPipelineRunningCommand(pipelineId))
                }
            }

            val second = dataGateway.transaction.createMediaPipeline(createCommand(ids, "$pipelineId-second"))

            assertThat(second).isEqualTo(CreateMediaPipelineResult.ActivePipelineExists)
        }
    }

    @Test
    fun createMediaPipelineShouldAllowNewPipelineAfterTerminalState() {
        listOf("SUCCEEDED", "FAILED", "CANCELED").forEach { terminal ->
            val ids = seedMedia(videoStatus = "UPLOADED")
            val pipelineId = "pipeline-terminal-${terminal.lowercase()}-${ids.videoId}"
            dataGateway.transaction.createMediaPipeline(createCommand(ids, pipelineId))
            when (terminal) {
                "SUCCEEDED" -> {
                    dataGateway.transaction.markMediaPipelineQueued(MarkMediaPipelineQueuedCommand(pipelineId))
                    assertThat(dataGateway.transaction.completeMediaPipeline(completeCommand(ids, pipelineId)))
                        .isEqualTo(CompleteMediaPipelineResult.Succeeded)
                    videosMapper.markSourceUploaded(ids.videoId, ids.sourceUrl, java.time.OffsetDateTime.now())
                }
                "FAILED" -> dataGateway.transaction.markMediaPipelineFailed(MarkMediaPipelineFailedCommand(pipelineId, "failed"))
                "CANCELED" -> dataGateway.transaction.markMediaPipelineCanceled(MarkMediaPipelineCanceledCommand(pipelineId, "canceled"))
            }

            val second = dataGateway.transaction.createMediaPipeline(createCommand(ids, "$pipelineId-second"))

            assertThat(second).isEqualTo(CreateMediaPipelineResult.Created)
        }
    }

    @Test
    fun createMediaPipelineShouldValidateTutorialAndSourceUrlMatchVideo() {
        val ids = seedMedia(videoStatus = "UPLOADED")

        val wrongSource = dataGateway.transaction.createMediaPipeline(
            createCommand(ids, "pipeline-wrong-source").copy(sourceUrl = "/file/private/videos/other/source.mp4")
        )
        val wrongTutorial = dataGateway.transaction.createMediaPipeline(
            createCommand(ids, "pipeline-wrong-tutorial").copy(tutorialId = ids.tutorialId + 1000)
        )

        assertThat(wrongSource).isEqualTo(CreateMediaPipelineResult.InvalidVideoState)
        assertThat(wrongTutorial).isEqualTo(CreateMediaPipelineResult.InvalidVideoState)
    }

    @Test
    fun mediaProcessingCommandsShouldUpdateVideoAndUploadedTracksSeparately() {
        val ids = seedMedia(videoStatus = "UPLOADED")
        videoTracksMapper.insert(VideoTracks(videoId = ids.videoId, language = "zh", kind = "SUBTITLE", rawUrl = "/file/private/videos/${ids.videoId}/zh.srt", status = "UPLOADED"))
        videoTracksMapper.insert(VideoTracks(videoId = ids.videoId, language = "en", kind = "SUBTITLE", rawUrl = "/file/private/videos/${ids.videoId}/en.srt", status = "READY"))

        val result = dataGateway.transaction.markVideoMediaProcessing(
            MarkVideoMediaProcessingCommand(ids.videoId, "pipeline-processing", listOf("zh", "en"))
        )
        val trackResult = dataGateway.transaction.markMediaTracksProcessing(
            MarkMediaTracksProcessingCommand(ids.videoId, listOf("zh", "en"))
        )

        assertThat(result).isEqualTo(MarkVideoMediaProcessingResult.Succeeded)
        assertThat(trackResult).isEqualTo(MarkMediaTracksProcessingResult.Succeeded)
        assertThat(videosMapper.findById(ids.videoId)?.status).isEqualTo("PROCESSING")
        assertThat(videoTracksMapper.listByVideoId(ids.videoId).associate { it.language to it.status })
            .containsEntry("zh", "PROCESSING")
            .containsEntry("en", "READY")
    }

    @Test
    fun mediaProcessingCommandShouldAllowFailedVideoRetry() {
        val ids = seedMedia(videoStatus = "FAILED")

        val result = dataGateway.transaction.markVideoMediaProcessing(
            MarkVideoMediaProcessingCommand(ids.videoId, "pipeline-processing", emptyList())
        )

        assertThat(result).isEqualTo(MarkVideoMediaProcessingResult.Succeeded)
        assertThat(videosMapper.findById(ids.videoId)?.status).isEqualTo("PROCESSING")
    }

    @Test
    fun mediaTrackCommandsShouldOnlyTouchSubtitleKind() {
        val ids = seedMedia(videoStatus = "UPLOADED")
        videoTracksMapper.insert(VideoTracks(videoId = ids.videoId, language = "zh", kind = "SUBTITLE", rawUrl = "/file/private/videos/${ids.videoId}/zh.srt", status = "UPLOADED"))
        videoTracksMapper.insert(VideoTracks(videoId = ids.videoId, language = "zh", kind = "CAPTION", rawUrl = "/file/private/videos/${ids.videoId}/caption/zh.srt", status = "UPLOADED"))
        dataGateway.transaction.createMediaPipeline(createCommand(ids, "pipeline-kind-${ids.videoId}"))
        dataGateway.transaction.markMediaPipelineQueued(MarkMediaPipelineQueuedCommand("pipeline-kind-${ids.videoId}"))

        dataGateway.transaction.markMediaTracksProcessing(MarkMediaTracksProcessingCommand(ids.videoId, listOf("zh")))
        val complete = dataGateway.transaction.completeMediaPipeline(
            completeCommand(ids, "pipeline-kind-${ids.videoId}").copy(
                tracks = listOf(CompleteMediaTrackOutput("zh", "/file/public/videos/${ids.videoId}/subtitles/zh.vtt")),
                outputResources = listOf(
                    UpsertMediaOutputResourceCommand("/file/public/videos/${ids.videoId}/hls/master.m3u8", "HLS_PLAYLIST", ownerId = ids.videoId, contentType = "application/vnd.apple.mpegurl", createdBy = ids.userId),
                    UpsertMediaOutputResourceCommand("/file/public/videos/${ids.videoId}/poster/cover.jpg", "IMAGE", ownerId = ids.videoId, contentType = "image/jpeg", createdBy = ids.userId),
                    UpsertMediaOutputResourceCommand("/file/public/videos/${ids.videoId}/subtitles/zh.vtt", "SUBTITLE", ownerId = ids.videoId, contentType = "text/vtt", createdBy = ids.userId),
                ),
            )
        )

        val tracks = videoTracksMapper.listByVideoId(ids.videoId).associateBy { it.kind }
        assertThat(complete).isEqualTo(CompleteMediaPipelineResult.Succeeded)
        assertThat(tracks["SUBTITLE"]?.status).isEqualTo("READY")
        assertThat(tracks["SUBTITLE"]?.vttUrl).endsWith("/subtitles/zh.vtt")
        assertThat(tracks["CAPTION"]?.status).isEqualTo("UPLOADED")
        assertThat(tracks["CAPTION"]?.vttUrl).isNull()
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
                durationMs = 28433,
                width = 1920,
                height = 1080,
                tracks = listOf(CompleteMediaTrackOutput("zh", "/file/public/videos/${ids.videoId}/subtitles/zh.vtt")),
                outputResources = listOf(
                    UpsertMediaOutputResourceCommand("/file/public/videos/${ids.videoId}/hls/master.m3u8", "HLS_PLAYLIST", ownerId = ids.videoId, contentType = "application/vnd.apple.mpegurl", createdBy = ids.userId),
                    UpsertMediaOutputResourceCommand("/file/public/videos/${ids.videoId}/poster/cover.jpg", "IMAGE", ownerId = ids.videoId, contentType = "image/jpeg", createdBy = ids.userId),
                    UpsertMediaOutputResourceCommand("/file/public/videos/${ids.videoId}/subtitles/zh.vtt", "SUBTITLE", ownerId = ids.videoId, contentType = "text/vtt", createdBy = ids.userId),
                ),
            )
        )

        assertThat(result).isEqualTo(CompleteMediaPipelineResult.Succeeded)
        val video = videosMapper.findById(ids.videoId)
        assertThat(video?.status).isEqualTo("READY")
        assertThat(video?.playbackUrl).endsWith("master.m3u8")
        assertThat(video?.durationMs).isEqualTo(28433)
        assertThat(video?.width).isEqualTo(1920)
        assertThat(video?.height).isEqualTo(1080)
        assertThat(videoTracksMapper.listByVideoId(ids.videoId).single().status).isEqualTo("READY")
        assertThat(mediaPipelinesMapper.findByPipelineId("pipeline-complete")?.status).isEqualTo("SUCCEEDED")
        assertThat(resourcesMapper.findByUrl("/file/public/videos/${ids.videoId}/hls/master.m3u8")?.createdBy).isEqualTo(ids.userId)
        assertThat(resourcesMapper.findByUrl("/file/public/videos/${ids.videoId}/hls/00001.ts")).isNull()
    }

    @Test
    fun completeMediaPipelineShouldRejectInvalidDurationWithoutSideEffects() {
        val ids = seedMedia(videoStatus = "UPLOADED")
        dataGateway.transaction.createMediaPipeline(createCommand(ids, "pipeline-invalid-duration"))
        dataGateway.transaction.markMediaPipelineQueued(MarkMediaPipelineQueuedCommand("pipeline-invalid-duration"))

        val result = dataGateway.transaction.completeMediaPipeline(
            completeCommand(ids, "pipeline-invalid-duration").copy(durationMs = 0)
        )

        assertThat(result).isEqualTo(CompleteMediaPipelineResult.InvalidPipelineState)
        assertThat(videosMapper.findById(ids.videoId)?.status).isEqualTo("UPLOADED")
        assertThat(videosMapper.findById(ids.videoId)?.durationMs).isNull()
        assertThat(mediaPipelinesMapper.findByPipelineId("pipeline-invalid-duration")?.status).isEqualTo("QUEUED")
        assertThat(resourcesMapper.findByUrl("/file/public/videos/${ids.videoId}/hls/master.m3u8")).isNull()
    }

    @Test
    fun markSourceUploadedShouldClearPreviousTranscodeOutputs() {
        val ids = seedMedia(videoStatus = "UPLOADED")
        completeQueuedPipeline(ids, "pipeline-clear-output-${ids.videoId}")
        assertThat(videosMapper.findById(ids.videoId)?.status).isEqualTo("READY")

        videosMapper.markSourceUploaded(ids.videoId, "${ids.sourceUrl}?replacement=1", OffsetDateTime.now())

        val video = videosMapper.findById(ids.videoId)
        assertThat(video?.status).isEqualTo("UPLOADED")
        assertThat(video?.sourceUrl).isEqualTo("${ids.sourceUrl}?replacement=1")
        assertThat(video?.playbackUrl).isNull()
        assertThat(video?.posterUrl).isNull()
        assertThat(video?.durationMs).isNull()
        assertThat(video?.width).isNull()
        assertThat(video?.height).isNull()
        assertThat(video?.mediaCompletedAt).isNull()
    }

    @Test
    fun completeMediaPipelineShouldPublishApprovedPrimaryVideo() {
        val ids = seedMedia(videoStatus = "UPLOADED")
        tutorialsMapper.updatePrimaryVideo(ids.tutorialId, ids.videoId)
        contentJdbc.update("UPDATE tutorials SET status = 'DRAFT', review_status = 'APPROVED', published_at = NULL WHERE id = ?", ids.tutorialId)

        completeQueuedPipeline(ids, "pipeline-publish-approved-${ids.videoId}")

        val tutorial = tutorialsMapper.findById(ids.tutorialId)
        assertThat(tutorial?.status).isEqualTo("PUBLISHED")
        assertThat(tutorial?.publishedAt).isNotNull
    }

    @Test
    fun completeMediaPipelineShouldUsePosterAsDefaultCoverWhenCoverIsEmpty() {
        val ids = seedMedia(videoStatus = "UPLOADED")
        val posterUrl = "/file/public/videos/${ids.videoId}/poster/cover.jpg"

        completeQueuedPipeline(ids, "pipeline-default-cover-${ids.videoId}")

        val tutorial = tutorialsMapper.findById(ids.tutorialId)
        assertThat(tutorial?.coverUrl).isEqualTo(posterUrl)
        assertThat(tutorial?.coverUpdatedAt).isNotNull
        assertThat(videosMapper.findById(ids.videoId)?.durationMs).isEqualTo(28433)
    }

    @Test
    fun completeMediaPipelineShouldNotOverwriteExistingCover() {
        val ids = seedMedia(videoStatus = "UPLOADED")
        val existingCover = "/file/public/tutorials/${ids.tutorialId}/cover.png"
        tutorialsMapper.updateCover(ids.tutorialId, existingCover, OffsetDateTime.now())

        completeQueuedPipeline(ids, "pipeline-keep-cover-${ids.videoId}")

        assertThat(tutorialsMapper.findById(ids.tutorialId)?.coverUrl).isEqualTo(existingCover)
    }

    @Test
    fun completeMediaPipelineShouldNotWriteCoverWhenPosterIsBlank() {
        val ids = seedMedia(videoStatus = "UPLOADED")
        dataGateway.transaction.createMediaPipeline(createCommand(ids, "pipeline-blank-poster-${ids.videoId}"))
        dataGateway.transaction.markMediaPipelineQueued(MarkMediaPipelineQueuedCommand("pipeline-blank-poster-${ids.videoId}"))

        val result = dataGateway.transaction.completeMediaPipeline(
            completeCommand(ids, "pipeline-blank-poster-${ids.videoId}").copy(
                posterUrl = "",
                outputResources = listOf(
                    UpsertMediaOutputResourceCommand("/file/public/videos/${ids.videoId}/hls/master.m3u8", "HLS_PLAYLIST", ownerId = ids.videoId, contentType = "application/vnd.apple.mpegurl", createdBy = ids.userId),
                ),
            )
        )

        assertThat(result).isEqualTo(CompleteMediaPipelineResult.Succeeded)
        assertThat(tutorialsMapper.findById(ids.tutorialId)?.coverUrl).isNull()
        assertThat(videosMapper.findById(ids.videoId)?.posterUrl).isNull()
    }

    @Test
    fun completeMediaPipelineShouldNotPublishNonApprovedTutorial() {
        val ids = seedMedia(videoStatus = "UPLOADED")
        tutorialsMapper.updatePrimaryVideo(ids.tutorialId, ids.videoId)
        contentJdbc.update("UPDATE tutorials SET status = 'DRAFT', review_status = 'PENDING_REVIEW', published_at = NULL WHERE id = ?", ids.tutorialId)

        completeQueuedPipeline(ids, "pipeline-publish-pending-${ids.videoId}")

        val tutorial = tutorialsMapper.findById(ids.tutorialId)
        assertThat(tutorial?.status).isNotEqualTo("PUBLISHED")
        assertThat(tutorial?.publishedAt).isNull()
    }

    @Test
    fun completeMediaPipelineShouldNotPublishNonPrimaryVideo() {
        val ids = seedMedia(videoStatus = "UPLOADED")
        val primary = Videos(tutorialId = ids.tutorialId, role = "PRIMARY", sortOrder = 1, playbackType = "HLS", status = "READY")
        videosMapper.insert(primary)
        tutorialsMapper.updatePrimaryVideo(ids.tutorialId, primary.id!!)
        contentJdbc.update("UPDATE tutorials SET status = 'DRAFT', review_status = 'APPROVED', published_at = NULL WHERE id = ?", ids.tutorialId)

        completeQueuedPipeline(ids, "pipeline-publish-non-primary-${ids.videoId}")

        val tutorial = tutorialsMapper.findById(ids.tutorialId)
        assertThat(tutorial?.status).isNotEqualTo("PUBLISHED")
        assertThat(tutorial?.publishedAt).isNull()
    }

    @Test
    fun completeMediaPipelineShouldNotRefreshExistingPublishedAt() {
        val ids = seedMedia(videoStatus = "UPLOADED")
        val publishedAt = OffsetDateTime.parse("2024-01-01T00:00:00Z")
        tutorialsMapper.updatePrimaryVideo(ids.tutorialId, ids.videoId)
        contentJdbc.update(
            "UPDATE tutorials SET status = 'PUBLISHED', review_status = 'APPROVED', published_at = ? WHERE id = ?",
            publishedAt,
            ids.tutorialId,
        )

        completeQueuedPipeline(ids, "pipeline-publish-existing-${ids.videoId}")

        assertThat(tutorialsMapper.findById(ids.tutorialId)?.publishedAt).isEqualTo(publishedAt)
    }

    @Test
    fun completeMediaPipelineShouldRejectPipelineVideoMismatch() {
        val pipelineIds = seedMedia(videoStatus = "UPLOADED")
        val otherIds = seedMedia(videoStatus = "UPLOADED")
        dataGateway.transaction.createMediaPipeline(createCommand(pipelineIds, "pipeline-mismatch"))
        dataGateway.transaction.markMediaPipelineQueued(MarkMediaPipelineQueuedCommand("pipeline-mismatch"))

        val result = dataGateway.transaction.completeMediaPipeline(
            CompleteMediaPipelineCommand(
                pipelineId = "pipeline-mismatch",
                videoId = otherIds.videoId,
                playbackUrl = "/file/public/videos/${otherIds.videoId}/hls/master.m3u8",
                posterUrl = "/file/public/videos/${otherIds.videoId}/poster/cover.jpg",
                durationMs = 28433,
                width = 1920,
                height = 1080,
                tracks = emptyList(),
                outputResources = emptyList(),
            )
        )

        assertThat(result).isEqualTo(CompleteMediaPipelineResult.InvalidPipelineState)
        assertThat(videosMapper.findById(otherIds.videoId)?.status).isEqualTo("UPLOADED")
        assertThat(mediaPipelinesMapper.findByPipelineId("pipeline-mismatch")?.status).isEqualTo("QUEUED")
    }

    @Test
    fun completeMediaPipelineShouldRejectMismatchedPipelineOutputPrefix() {
        val ids = seedMedia(videoStatus = "UPLOADED")
        dataGateway.transaction.createMediaPipeline(
            createCommand(ids, "pipeline-wrong-prefix").copy(outputPrefixUrl = "/file/public/videos/999/")
        )
        dataGateway.transaction.markMediaPipelineQueued(MarkMediaPipelineQueuedCommand("pipeline-wrong-prefix"))

        val result = dataGateway.transaction.completeMediaPipeline(completeCommand(ids, "pipeline-wrong-prefix"))

        assertThat(result).isEqualTo(CompleteMediaPipelineResult.InvalidPipelineState)
        assertThat(videosMapper.findById(ids.videoId)?.status).isEqualTo("UPLOADED")
        assertThat(mediaPipelinesMapper.findByPipelineId("pipeline-wrong-prefix")?.status).isEqualTo("QUEUED")
    }

    @Test
    fun completeMediaPipelineShouldRejectOutputUrlsOutsidePipelinePrefix() {
        val ids = seedMedia(videoStatus = "UPLOADED")
        videoTracksMapper.insert(VideoTracks(videoId = ids.videoId, language = "zh", kind = "SUBTITLE", rawUrl = "/file/private/videos/${ids.videoId}/zh.srt", status = "PROCESSING"))
        dataGateway.transaction.createMediaPipeline(createCommand(ids, "pipeline-outside-urls"))
        dataGateway.transaction.markMediaPipelineQueued(MarkMediaPipelineQueuedCommand("pipeline-outside-urls"))

        val playback = dataGateway.transaction.completeMediaPipeline(
            completeCommand(ids, "pipeline-outside-urls").copy(
                playbackUrl = "/file/public/videos/999/hls/master.m3u8",
            )
        )
        val poster = dataGateway.transaction.completeMediaPipeline(
            completeCommand(ids, "pipeline-outside-urls").copy(
                posterUrl = "/file/public/videos/999/poster/cover.jpg",
            )
        )
        val track = dataGateway.transaction.completeMediaPipeline(
            completeCommand(ids, "pipeline-outside-urls").copy(
                tracks = listOf(CompleteMediaTrackOutput("zh", "/file/public/videos/999/subtitles/zh.vtt")),
            )
        )
        val resource = dataGateway.transaction.completeMediaPipeline(
            completeCommand(ids, "pipeline-outside-urls").copy(
                outputResources = listOf(
                    UpsertMediaOutputResourceCommand("/file/public/videos/999/hls/master.m3u8", "HLS_PLAYLIST", ownerId = ids.videoId, contentType = "application/vnd.apple.mpegurl", createdBy = ids.userId),
                ),
            )
        )

        assertThat(listOf(playback, poster, track, resource)).containsOnly(CompleteMediaPipelineResult.InvalidPipelineState)
        assertThat(videosMapper.findById(ids.videoId)?.status).isEqualTo("UPLOADED")
        assertThat(videoTracksMapper.listByVideoId(ids.videoId).single().status).isEqualTo("PROCESSING")
        assertThat(mediaPipelinesMapper.findByPipelineId("pipeline-outside-urls")?.status).isEqualTo("QUEUED")
        assertThat(resourcesMapper.findByUrl("/file/public/videos/999/hls/master.m3u8")).isNull()
    }

    @Test
    fun completeMediaPipelineShouldAllowEmptyTracks() {
        val ids = seedMedia(videoStatus = "UPLOADED")
        dataGateway.transaction.createMediaPipeline(createCommand(ids, "pipeline-empty-tracks"))
        dataGateway.transaction.markMediaPipelineQueued(MarkMediaPipelineQueuedCommand("pipeline-empty-tracks"))

        val result = dataGateway.transaction.completeMediaPipeline(completeCommand(ids, "pipeline-empty-tracks"))

        assertThat(result).isEqualTo(CompleteMediaPipelineResult.Succeeded)
        assertThat(videosMapper.findById(ids.videoId)?.status).isEqualTo("READY")
        assertThat(mediaPipelinesMapper.findByPipelineId("pipeline-empty-tracks")?.status).isEqualTo("SUCCEEDED")
    }

    @Test
    fun completeMediaPipelineShouldRejectMissingSubtitleTrackBeforeWritingOutputs() {
        val ids = seedMedia(videoStatus = "UPLOADED")
        dataGateway.transaction.createMediaPipeline(createCommand(ids, "pipeline-missing-track"))
        dataGateway.transaction.markMediaPipelineQueued(MarkMediaPipelineQueuedCommand("pipeline-missing-track"))
        val missingVtt = "/file/public/videos/${ids.videoId}/subtitles/ja.vtt"

        val result = dataGateway.transaction.completeMediaPipeline(
            completeCommand(ids, "pipeline-missing-track").copy(
                tracks = listOf(CompleteMediaTrackOutput("ja", missingVtt)),
                outputResources = listOf(
                    UpsertMediaOutputResourceCommand("/file/public/videos/${ids.videoId}/hls/master.m3u8", "HLS_PLAYLIST", ownerId = ids.videoId, contentType = "application/vnd.apple.mpegurl", createdBy = ids.userId),
                    UpsertMediaOutputResourceCommand(missingVtt, "SUBTITLE", ownerId = ids.videoId, contentType = "text/vtt", createdBy = ids.userId),
                ),
            )
        )

        assertThat(result).isEqualTo(CompleteMediaPipelineResult.InvalidPipelineState)
        assertThat(videosMapper.findById(ids.videoId)?.status).isEqualTo("UPLOADED")
        assertThat(mediaPipelinesMapper.findByPipelineId("pipeline-missing-track")?.status).isEqualTo("QUEUED")
        assertThat(resourcesMapper.findByUrl(missingVtt)).isNull()
        assertThat(resourcesMapper.findByUrl("/file/public/videos/${ids.videoId}/hls/master.m3u8")).isNull()
    }

    @Test
    fun completeMediaPipelineShouldRejectDuplicateTrackLanguages() {
        val ids = seedMedia(videoStatus = "UPLOADED")
        videoTracksMapper.insert(VideoTracks(videoId = ids.videoId, language = "zh", kind = "SUBTITLE", rawUrl = "/file/private/videos/${ids.videoId}/zh.srt", status = "PROCESSING"))
        dataGateway.transaction.createMediaPipeline(createCommand(ids, "pipeline-duplicate-track"))
        dataGateway.transaction.markMediaPipelineQueued(MarkMediaPipelineQueuedCommand("pipeline-duplicate-track"))

        val result = dataGateway.transaction.completeMediaPipeline(
            completeCommand(ids, "pipeline-duplicate-track").copy(
                tracks = listOf(
                    CompleteMediaTrackOutput("zh", "/file/public/videos/${ids.videoId}/subtitles/zh.vtt"),
                    CompleteMediaTrackOutput("zh", "/file/public/videos/${ids.videoId}/subtitles/zh-alt.vtt"),
                ),
            )
        )

        assertThat(result).isEqualTo(CompleteMediaPipelineResult.InvalidPipelineState)
        assertThat(videosMapper.findById(ids.videoId)?.status).isEqualTo("UPLOADED")
        assertThat(videoTracksMapper.listByVideoId(ids.videoId).single().status).isEqualTo("PROCESSING")
        assertThat(mediaPipelinesMapper.findByPipelineId("pipeline-duplicate-track")?.status).isEqualTo("QUEUED")
    }

    @Test
    fun completeMediaPipelineShouldRejectMissingRequiredOutputResources() {
        val ids = seedMedia(videoStatus = "UPLOADED")
        videoTracksMapper.insert(VideoTracks(videoId = ids.videoId, language = "zh", kind = "SUBTITLE", rawUrl = "/file/private/videos/${ids.videoId}/zh.srt", status = "PROCESSING"))
        dataGateway.transaction.createMediaPipeline(createCommand(ids, "pipeline-missing-resource"))
        dataGateway.transaction.markMediaPipelineQueued(MarkMediaPipelineQueuedCommand("pipeline-missing-resource"))
        val playbackUrl = "/file/public/videos/${ids.videoId}/hls/master.m3u8"
        val posterUrl = "/file/public/videos/${ids.videoId}/poster/cover.jpg"
        val vttUrl = "/file/public/videos/${ids.videoId}/subtitles/zh.vtt"

        val missingPoster = dataGateway.transaction.completeMediaPipeline(
            completeCommand(ids, "pipeline-missing-resource").copy(
                tracks = listOf(CompleteMediaTrackOutput("zh", vttUrl)),
                outputResources = listOf(
                    UpsertMediaOutputResourceCommand(playbackUrl, "HLS_PLAYLIST", ownerId = ids.videoId, contentType = "application/vnd.apple.mpegurl", createdBy = ids.userId),
                    UpsertMediaOutputResourceCommand(vttUrl, "SUBTITLE", ownerId = ids.videoId, contentType = "text/vtt", createdBy = ids.userId),
                ),
            )
        )
        val missingVtt = dataGateway.transaction.completeMediaPipeline(
            completeCommand(ids, "pipeline-missing-resource").copy(
                tracks = listOf(CompleteMediaTrackOutput("zh", vttUrl)),
                outputResources = listOf(
                    UpsertMediaOutputResourceCommand(playbackUrl, "HLS_PLAYLIST", ownerId = ids.videoId, contentType = "application/vnd.apple.mpegurl", createdBy = ids.userId),
                    UpsertMediaOutputResourceCommand(posterUrl, "IMAGE", ownerId = ids.videoId, contentType = "image/jpeg", createdBy = ids.userId),
                ),
            )
        )

        assertThat(listOf(missingPoster, missingVtt)).containsOnly(CompleteMediaPipelineResult.InvalidPipelineState)
        assertThat(videosMapper.findById(ids.videoId)?.status).isEqualTo("UPLOADED")
        assertThat(videoTracksMapper.listByVideoId(ids.videoId).single().status).isEqualTo("PROCESSING")
        assertThat(mediaPipelinesMapper.findByPipelineId("pipeline-missing-resource")?.status).isEqualTo("QUEUED")
        assertThat(resourcesMapper.findByUrl(playbackUrl)).isNull()
        assertThat(resourcesMapper.findByUrl(posterUrl)).isNull()
        assertThat(resourcesMapper.findByUrl(vttUrl)).isNull()
    }

    @Test
    fun completeMediaPipelineShouldUpsertResourceByUrlWithoutOverwritingCreatedBy() {
        val ids = seedMedia(videoStatus = "UPLOADED")
        dataGateway.transaction.createMediaPipeline(createCommand(ids, "pipeline-upsert"))
        dataGateway.transaction.markMediaPipelineQueued(MarkMediaPipelineQueuedCommand("pipeline-upsert"))
        val resourceUrl = "/file/public/videos/${ids.videoId}/hls/master.m3u8"
        val posterUrl = "/file/public/videos/${ids.videoId}/poster/cover.jpg"

        val first = dataGateway.transaction.completeMediaPipeline(
            CompleteMediaPipelineCommand(
                pipelineId = "pipeline-upsert",
                videoId = ids.videoId,
                playbackUrl = resourceUrl,
                posterUrl = posterUrl,
                durationMs = 28433,
                width = 1920,
                height = 1080,
                tracks = emptyList(),
                outputResources = listOf(
                    UpsertMediaOutputResourceCommand(resourceUrl, "HLS_PLAYLIST", ownerId = ids.videoId, contentType = "application/vnd.apple.mpegurl", createdBy = ids.userId),
                    UpsertMediaOutputResourceCommand(posterUrl, "IMAGE", ownerId = ids.videoId, contentType = "image/jpeg", createdBy = ids.userId),
                ),
            )
        )
        val second = dataGateway.transaction.completeMediaPipeline(
            CompleteMediaPipelineCommand(
                pipelineId = "pipeline-upsert",
                videoId = ids.videoId,
                playbackUrl = resourceUrl,
                posterUrl = posterUrl,
                durationMs = 28433,
                width = 1920,
                height = 1080,
                tracks = emptyList(),
                outputResources = listOf(
                    UpsertMediaOutputResourceCommand(resourceUrl, "HLS_PLAYLIST", ownerId = ids.videoId, contentType = "application/x-mpegURL", createdBy = ids.userId + 1),
                    UpsertMediaOutputResourceCommand(posterUrl, "IMAGE", ownerId = ids.videoId, contentType = "image/jpeg", createdBy = ids.userId + 1),
                ),
            )
        )

        val resource = resourcesMapper.findByUrl(resourceUrl)
        assertThat(first).isEqualTo(CompleteMediaPipelineResult.Succeeded)
        assertThat(second).isEqualTo(CompleteMediaPipelineResult.Succeeded)
        assertThat(resource?.status).isEqualTo("READY")
        assertThat(resource?.contentType).isEqualTo("application/x-mpegURL")
        assertThat(resource?.createdBy).isEqualTo(ids.userId)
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
        sourceUrl = ids.sourceUrl,
        outputPrefixUrl = "/file/public/videos/${ids.videoId}/",
        submittedBy = ids.userId,
        reviewRecordId = null,
    )

    private fun completeCommand(ids: SeedIds, pipelineId: String) = CompleteMediaPipelineCommand(
        pipelineId = pipelineId,
        videoId = ids.videoId,
        playbackUrl = "/file/public/videos/${ids.videoId}/hls/master.m3u8",
        posterUrl = "/file/public/videos/${ids.videoId}/poster/cover.jpg",
                durationMs = 28433,
                width = 1920,
                height = 1080,
        tracks = emptyList(),
        outputResources = listOf(
            UpsertMediaOutputResourceCommand("/file/public/videos/${ids.videoId}/hls/master.m3u8", "HLS_PLAYLIST", ownerId = ids.videoId, contentType = "application/vnd.apple.mpegurl", createdBy = ids.userId),
            UpsertMediaOutputResourceCommand("/file/public/videos/${ids.videoId}/poster/cover.jpg", "IMAGE", ownerId = ids.videoId, contentType = "image/jpeg", createdBy = ids.userId),
        ),
    )

    private fun completeQueuedPipeline(ids: SeedIds, pipelineId: String): CompleteMediaPipelineResult {
        dataGateway.transaction.createMediaPipeline(createCommand(ids, pipelineId))
        dataGateway.transaction.markMediaPipelineQueued(MarkMediaPipelineQueuedCommand(pipelineId))
        return dataGateway.transaction.completeMediaPipeline(completeCommand(ids, pipelineId))
    }

    private fun seedMedia(videoStatus: String): SeedIds {
        val unique = UUID.randomUUID().toString().replace("-", "").take(8)
        val user = authTestDataFactory.createUserWithPassword("media_t_$unique", "Media Tx", "media_t_$unique@test.com", "123456")
        val community = communityTestDataFactory.createCommunity("Media Tx $unique", "media-tx-$unique", user.id!!)
        val tutorial = Tutorials(communityId = community.id!!, authorUserId = user.id!!, title = "Media Tx Tutorial", status = "DRAFT", reviewStatus = "DRAFT")
        tutorialsMapper.insert(tutorial)
        val sourceUrl = "/file/private/videos/${unique}/source.mp4"
        val video = Videos(
            tutorialId = tutorial.id!!,
            sourceUrl = sourceUrl,
            playbackType = "HLS",
            status = videoStatus,
        )
        videosMapper.insert(video)
        return SeedIds(user.id!!, tutorial.id!!, video.id!!, sourceUrl)
    }

    private data class SeedIds(val userId: Long, val tutorialId: Long, val videoId: Long, val sourceUrl: String)
}
