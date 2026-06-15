package com.meow.tutorial.service

import com.meow.auth.fixture.AuthTestDataFactory
import com.meow.common.exception.ApiErrorCodes
import com.meow.common.exception.BusinessException
import com.meow.common.util.TestSql
import com.meow.community.fixture.CommunityTestDataFactory
import com.meow.content.entity.Tutorials
import com.meow.content.entity.Videos
import com.meow.content.entity.Resources
import com.meow.gateway.internal.mapper.content.ResourcesMapper
import com.meow.gateway.internal.mapper.content.TutorialReviewRecordsMapper
import com.meow.gateway.internal.mapper.content.TutorialsMapper
import com.meow.gateway.internal.mapper.content.VideosMapper
import com.meow.resource.service.StorageObjectClient
import com.meow.security.LoginUser
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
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
class TutorialReviewApproveTest {
    @Autowired private lateinit var service: TutorialMediaService
    @Autowired private lateinit var authTestDataFactory: AuthTestDataFactory
    @Autowired private lateinit var communityTestDataFactory: CommunityTestDataFactory
    @Autowired private lateinit var tutorialsMapper: TutorialsMapper
    @Autowired private lateinit var videosMapper: VideosMapper
    @Autowired private lateinit var resourcesMapper: ResourcesMapper
    @Autowired private lateinit var reviewRecordsMapper: TutorialReviewRecordsMapper
    @Autowired private lateinit var storageObjectClient: StorageObjectClient
    @Autowired @Qualifier("contentJdbcTemplate") private lateinit var contentJdbc: JdbcTemplate

    @AfterEach
    fun clearSecurity() {
        SecurityContextHolder.clearContext()
    }

    @Test
    fun approveShouldWriteReviewRecordAndPublishReadyVideo() {
        val ids = seedTutorialWithVideo("READY")
        login(ids.adminUserId, "ADMIN")

        val response = service.approveReview(ids.tutorialId)

        assertThat(response.pipelineId).isEmpty()
        assertThat(response.videoStatus).isEqualTo("READY")
        assertThat(tutorialsMapper.findById(ids.tutorialId)?.reviewStatus).isEqualTo("APPROVED")
        assertThat(tutorialsMapper.findById(ids.tutorialId)?.status).isEqualTo("PUBLISHED")
        assertThat(reviewRecordsMapper.countByTutorialIdAndAction(ids.tutorialId, "APPROVE")).isEqualTo(1)
    }

    @Test
    fun approveShouldRejectNonReadyVideo() {
        val ids = seedTutorialWithVideo("CREATED")
        login(ids.adminUserId, "ADMIN")

        val ex = assertThrows<BusinessException> { service.approveReview(ids.tutorialId) }

        assertThat(ex.code).isEqualTo(ApiErrorCodes.RESOURCE_NOT_READY)
    }

    @Test
    fun approveShouldRejectUploadedVideoWithoutTranscode() {
        val ids = seedTutorialWithVideo("UPLOADED")
        login(ids.adminUserId, "ADMIN")

        val ex = assertThrows<BusinessException> { service.approveReview(ids.tutorialId) }

        assertThat(ex.code).isEqualTo(ApiErrorCodes.RESOURCE_NOT_READY)
        assertThat(tutorialsMapper.findById(ids.tutorialId)?.reviewStatus).isEqualTo("PENDING_REVIEW")
        assertThat(reviewRecordsMapper.countByTutorialIdAndAction(ids.tutorialId, "APPROVE")).isEqualTo(0)
    }

    @Test
    fun approveShouldRejectReadyVideoWithoutPlaybackUrl() {
        val ids = seedTutorialWithVideo("READY", playbackReady = false)
        login(ids.adminUserId, "ADMIN")

        val ex = assertThrows<BusinessException> { service.approveReview(ids.tutorialId) }

        assertThat(ex.code).isEqualTo(ApiErrorCodes.RESOURCE_NOT_READY)
        assertThat(reviewRecordsMapper.countByTutorialIdAndAction(ids.tutorialId, "APPROVE")).isEqualTo(0)
    }

    @Test
    fun approveShouldRejectMissingSource() {
        val ids = seedTutorialWithVideo("READY", sourceReady = false)
        login(ids.adminUserId, "ADMIN")

        val ex = assertThrows<BusinessException> { service.approveReview(ids.tutorialId) }

        assertThat(ex.code).isEqualTo(ApiErrorCodes.RESOURCE_NOT_READY)
        assertThat(reviewRecordsMapper.countByTutorialIdAndAction(ids.tutorialId, "APPROVE")).isEqualTo(0)
    }

    @Test
    fun approveShouldRejectNonPendingReview() {
        val ids = seedTutorialWithVideo("READY")
        tutorialsMapper.rejectReview(ids.tutorialId, ids.adminUserId, "needs changes", java.time.OffsetDateTime.now())
        login(ids.adminUserId, "ADMIN")

        val ex = assertThrows<BusinessException> { service.approveReview(ids.tutorialId) }

        assertThat(ex.code).isEqualTo(ApiErrorCodes.STATUS_INVALID)
        assertThat(reviewRecordsMapper.countByTutorialIdAndAction(ids.tutorialId, "APPROVE")).isEqualTo(0)
    }

    private fun seedTutorialWithVideo(videoStatus: String, playbackReady: Boolean = true, sourceReady: Boolean = true): SeedIds {
        val unique = System.nanoTime().toString()
        val admin = authTestDataFactory.createUserWithPassword("review_admin_$unique", "Admin", "review_admin_$unique@test.com", "123456")
        val community = communityTestDataFactory.createCommunity("Review $unique", "review-$unique", admin.id!!)
        val sourceUrl = "/file/private/tutorials/$unique/source/tutorial.md"
        val tutorial = Tutorials(communityId = community.id!!, authorUserId = admin.id!!, title = "Review Tutorial", sourceUrl = sourceUrl.takeIf { sourceReady }, reviewStatus = "PENDING_REVIEW")
        tutorialsMapper.insert(tutorial)
        if (sourceReady) {
            contentJdbc.update("UPDATE tutorials SET source_url = ? WHERE id = ?", sourceUrl, tutorial.id!!)
            storageObjectClient.putText(
                sourceUrl,
                "text/markdown",
                """
                ---
                00:00:00.000 - 00:00:01.000
                ---
                ## Step 1
                Do it
                """.trimIndent(),
            )
            resourcesMapper.insert(
                Resources(
                    url = sourceUrl,
                    resourceType = "TUTORIAL_SOURCE",
                    ownerType = "TUTORIAL",
                    ownerId = tutorial.id!!,
                    fileName = "tutorial.md",
                    contentType = "text/markdown",
                    visibility = "PRIVATE",
                    status = "READY",
                    createdBy = admin.id!!,
                )
            )
        }
        val video = Videos(
            tutorialId = tutorial.id!!,
            sourceUrl = "/file/private/videos/$unique/raw/source.mp4",
            playbackUrl = "/file/public/videos/$unique/hls/master.m3u8".takeIf { playbackReady },
            durationMs = 1000L.takeIf { playbackReady },
            status = videoStatus,
        )
        videosMapper.insert(video)
        if (playbackReady) {
            contentJdbc.update(
                "UPDATE videos SET playback_url = ?, duration_ms = 1000 WHERE id = ?",
                "/file/public/videos/$unique/hls/master.m3u8",
                video.id!!,
            )
        }
        tutorialsMapper.updatePrimaryVideo(tutorial.id!!, video.id!!)
        return SeedIds(admin.id!!, tutorial.id!!, video.id!!)
    }

    private fun login(userId: Long, role: String) {
        SecurityContextHolder.getContext().authentication =
            UsernamePasswordAuthenticationToken(LoginUser(userId, "admin", role), null, emptyList())
    }

    private data class SeedIds(val adminUserId: Long, val tutorialId: Long, val videoId: Long)
}
