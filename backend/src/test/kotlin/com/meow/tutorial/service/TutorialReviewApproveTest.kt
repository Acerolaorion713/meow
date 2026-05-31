package com.meow.tutorial.service

import com.meow.auth.fixture.AuthTestDataFactory
import com.meow.common.exception.ApiErrorCodes
import com.meow.common.exception.BusinessException
import com.meow.common.util.TestSql
import com.meow.community.fixture.CommunityTestDataFactory
import com.meow.content.entity.Tutorials
import com.meow.content.entity.Videos
import com.meow.gateway.internal.mapper.content.TutorialReviewRecordsMapper
import com.meow.gateway.internal.mapper.content.TutorialsMapper
import com.meow.gateway.internal.mapper.content.VideosMapper
import com.meow.media.client.exception.MediaClientException
import com.meow.media.orchestration.MediaOrchestrationService
import com.meow.media.orchestration.dto.MediaPipelineSubmissionResult
import com.meow.security.LoginUser
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.ArgumentMatchers.anyLong
import org.mockito.ArgumentMatchers.eq
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.mock.mockito.MockBean
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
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
    @Autowired private lateinit var reviewRecordsMapper: TutorialReviewRecordsMapper

    @MockBean private lateinit var mediaOrchestrationService: MediaOrchestrationService

    @AfterEach
    fun clearSecurity() {
        SecurityContextHolder.clearContext()
    }

    @Test
    fun approveShouldWriteReviewRecordAndSubmitMedia() {
        val ids = seedTutorialWithVideo("UPLOADED")
        login(ids.adminUserId, "ADMIN")
        `when`(mediaOrchestrationService.submitForVideo(eq(ids.videoId), eq(ids.adminUserId), anyLong()))
            .thenReturn(MediaPipelineSubmissionResult("pipeline-review", ids.videoId, "QUEUED"))

        val response = service.approveReview(ids.tutorialId)

        assertThat(response.pipelineId).isEqualTo("pipeline-review")
        assertThat(tutorialsMapper.findById(ids.tutorialId)?.reviewStatus).isEqualTo("APPROVED")
        assertThat(reviewRecordsMapper.countByTutorialIdAndAction(ids.tutorialId, "APPROVE")).isEqualTo(1)
        verify(mediaOrchestrationService).submitForVideo(eq(ids.videoId), eq(ids.adminUserId), anyLong())
    }

    @Test
    fun approveShouldRejectNonUploadedVideo() {
        val ids = seedTutorialWithVideo("CREATED")
        login(ids.adminUserId, "ADMIN")

        val ex = assertThrows<BusinessException> { service.approveReview(ids.tutorialId) }

        assertThat(ex.code).isEqualTo(ApiErrorCodes.RESOURCE_NOT_READY)
    }

    @Test
    fun approveShouldMapMediaClientFailureToConflictCode() {
        val ids = seedTutorialWithVideo("UPLOADED")
        login(ids.adminUserId, "ADMIN")
        `when`(mediaOrchestrationService.submitForVideo(eq(ids.videoId), eq(ids.adminUserId), anyLong()))
            .thenThrow(MediaClientException("media unavailable"))

        val ex = assertThrows<BusinessException> { service.approveReview(ids.tutorialId) }

        assertThat(ex.code).isEqualTo(ApiErrorCodes.RESOURCE_PROCESSING)
        assertThat(tutorialsMapper.findById(ids.tutorialId)?.reviewStatus).isEqualTo("APPROVED")
        assertThat(reviewRecordsMapper.countByTutorialIdAndAction(ids.tutorialId, "APPROVE")).isEqualTo(1)
    }

    @Test
    fun approveShouldMapPipelineCreateConflictToConflictCode() {
        val ids = seedTutorialWithVideo("UPLOADED")
        login(ids.adminUserId, "ADMIN")
        `when`(mediaOrchestrationService.submitForVideo(eq(ids.videoId), eq(ids.adminUserId), anyLong()))
            .thenThrow(IllegalStateException("Media pipeline already exists: pipeline-review"))

        val ex = assertThrows<BusinessException> { service.approveReview(ids.tutorialId) }

        assertThat(ex.code).isEqualTo(ApiErrorCodes.RESOURCE_PROCESSING)
        assertThat(ex.message).contains("Media pipeline already exists")
        assertThat(tutorialsMapper.findById(ids.tutorialId)?.reviewStatus).isEqualTo("APPROVED")
        assertThat(reviewRecordsMapper.countByTutorialIdAndAction(ids.tutorialId, "APPROVE")).isEqualTo(1)
    }

    private fun seedTutorialWithVideo(videoStatus: String): SeedIds {
        val unique = System.nanoTime().toString()
        val admin = authTestDataFactory.createUserWithPassword("review_admin_$unique", "Admin", "review_admin_$unique@test.com", "123456")
        val community = communityTestDataFactory.createCommunity("Review $unique", "review-$unique", admin.id!!)
        val tutorial = Tutorials(communityId = community.id!!, authorUserId = admin.id!!, title = "Review Tutorial", reviewStatus = "PENDING_REVIEW")
        tutorialsMapper.insert(tutorial)
        val video = Videos(tutorialId = tutorial.id!!, sourceUrl = "/file/private/videos/$unique/raw/source.mp4", status = videoStatus)
        videosMapper.insert(video)
        tutorialsMapper.updatePrimaryVideo(tutorial.id!!, video.id!!)
        return SeedIds(admin.id!!, tutorial.id!!, video.id!!)
    }

    private fun login(userId: Long, role: String) {
        SecurityContextHolder.getContext().authentication =
            UsernamePasswordAuthenticationToken(LoginUser(userId, "admin", role), null, emptyList())
    }

    private data class SeedIds(val adminUserId: Long, val tutorialId: Long, val videoId: Long)
}
