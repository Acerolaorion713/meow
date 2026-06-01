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
import com.meow.security.LoginUser
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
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
    fun approveShouldRejectNonPendingReview() {
        val ids = seedTutorialWithVideo("READY")
        tutorialsMapper.rejectReview(ids.tutorialId, ids.adminUserId, "needs changes", java.time.OffsetDateTime.now())
        login(ids.adminUserId, "ADMIN")

        val ex = assertThrows<BusinessException> { service.approveReview(ids.tutorialId) }

        assertThat(ex.code).isEqualTo(ApiErrorCodes.STATUS_INVALID)
        assertThat(reviewRecordsMapper.countByTutorialIdAndAction(ids.tutorialId, "APPROVE")).isEqualTo(0)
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
