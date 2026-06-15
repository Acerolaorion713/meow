package com.meow.review

import com.meow.auth.entity.User
import com.meow.auth.enums.UserRole
import com.meow.auth.fixture.AuthTestDataFactory
import com.meow.common.exception.ApiErrorCodes
import com.meow.common.support.TestTokenHelper
import com.meow.common.util.TestSql
import com.meow.community.fixture.CommunityTestDataFactory
import com.meow.content.entity.Resources
import com.meow.content.entity.TutorialReviewRecords
import com.meow.content.entity.Tutorials
import com.meow.content.entity.Videos
import com.meow.gateway.internal.mapper.content.ResourcesMapper
import com.meow.gateway.internal.mapper.content.TutorialReviewRecordsMapper
import com.meow.gateway.internal.mapper.content.TutorialsMapper
import com.meow.gateway.internal.mapper.content.VideoTracksMapper
import com.meow.gateway.internal.mapper.content.VideosMapper
import com.meow.resource.service.StorageObjectClient
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.hamcrest.Matchers.greaterThanOrEqualTo
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.jdbc.Sql
import org.springframework.test.context.jdbc.Sql.ExecutionPhase
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Sql(
    scripts = [TestSql.IDENTITY_SCHEMA, TestSql.CONTENT_SCHEMA, TestSql.RECORD_SCHEMA, TestSql.STORAGE_SCHEMA, TestSql.IDENTITY_CLEANUP, TestSql.CONTENT_CLEANUP, TestSql.RECORD_CLEANUP, TestSql.STORAGE_CLEANUP],
    executionPhase = ExecutionPhase.BEFORE_TEST_METHOD,
)
@Sql(scripts = [TestSql.IDENTITY_CLEANUP, TestSql.CONTENT_CLEANUP, TestSql.RECORD_CLEANUP, TestSql.STORAGE_CLEANUP], executionPhase = ExecutionPhase.AFTER_TEST_METHOD)
class AdminReviewApiTest {
    @Autowired private lateinit var mockMvc: MockMvc
    @Autowired private lateinit var tokenHelper: TestTokenHelper
    @Autowired private lateinit var authFactory: AuthTestDataFactory
    @Autowired private lateinit var communityFactory: CommunityTestDataFactory
    @Autowired private lateinit var tutorialsMapper: TutorialsMapper
    @Autowired private lateinit var videosMapper: VideosMapper
    @Autowired private lateinit var videoTracksMapper: VideoTracksMapper
    @Autowired private lateinit var resourcesMapper: ResourcesMapper
    @Autowired private lateinit var reviewRecordsMapper: TutorialReviewRecordsMapper
    @Autowired private lateinit var storageObjectClient: StorageObjectClient
    @Autowired @Qualifier("contentJdbcTemplate") private lateinit var contentJdbc: JdbcTemplate
    @Autowired @Qualifier("recordJdbcTemplate") private lateinit var recordJdbc: JdbcTemplate

    @Test
    fun adminReviewEndpointsShouldRequireAdmin() {
        val user = user("normal", UserRole.USER)
        val admin = user("admin", UserRole.ADMIN)

        mockMvc.perform(get("/api/admin/reviews"))
            .andExpect(status().isUnauthorized)

        mockMvc.perform(get("/api/admin/reviews").header(HttpHeaders.AUTHORIZATION, bearer(user)))
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.FORBIDDEN))

        mockMvc.perform(get("/api/admin/reviews").header(HttpHeaders.AUTHORIZATION, "Bearer invalid-token"))
            .andExpect(status().isUnauthorized)

        mockMvc.perform(get("/api/admin/reviews").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(0))
    }

    @Test
    fun adminReviewReadApisShouldReturnOverviewListDetailStructureAndRecords() {
        val admin = user("admin", UserRole.ADMIN)
        val creator = user("creator", UserRole.CREATOR)
        val pending = seedReviewTutorial(admin, creator, "PENDING_REVIEW", "Admin Pending")
        seedReviewTutorial(admin, creator, "APPROVED", "Admin Approved")
        seedReviewTutorial(admin, creator, "REJECTED", "Admin Rejected")
        seedReviewTutorial(admin, creator, "DRAFT", "Hidden Draft", readyForList = false)

        mockMvc.perform(get("/api/admin/reviews/overview").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.pendingCount").value(greaterThanOrEqualTo(1)))
            .andExpect(jsonPath("$.data.approvedCount").value(greaterThanOrEqualTo(1)))
            .andExpect(jsonPath("$.data.rejectedCount").value(greaterThanOrEqualTo(1)))

        mockMvc.perform(get("/api/admin/reviews?reviewStatus=PENDING_REVIEW&keyword=Admin Pending&page=1&size=20").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.items[0].id").value(pending.tutorialId))
            .andExpect(jsonPath("$.data.items[0].creator.username").value(creator.username))
            .andExpect(jsonPath("$.data.items[0].hasSource").value(true))
            .andExpect(jsonPath("$.data.items[0].hasSubtitle").value(true))

        mockMvc.perform(get("/api/admin/reviews/${pending.tutorialId}").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.tutorial.id").value(pending.tutorialId))
            .andExpect(jsonPath("$.data.tutorial.createdAt").isNotEmpty)
            .andExpect(jsonPath("$.data.tutorial.updatedAt").isNotEmpty)
            .andExpect(jsonPath("$.data.source.url").value(org.hamcrest.Matchers.containsString("?expires=")))
            .andExpect(jsonPath("$.data.video.playbackUrl").value("/file/public/videos/${pending.videoId}/hls/master.m3u8"))
            .andExpect(jsonPath("$.data.video.tracks[0].id").value(org.hamcrest.Matchers.greaterThan(0)))
            .andExpect(jsonPath("$.data.video.tracks[0].label").value("Chinese"))
            .andExpect(jsonPath("$.data.video.tracks[0].url").value(org.hamcrest.Matchers.containsString("?expires=")))
            .andExpect(jsonPath("$.data.structureCheck.markdown.status").value("SUCCESS"))
            .andExpect(jsonPath("$.data.structureCheck.steps.total").value(2))
            .andExpect(jsonPath("$.data.structureCheck.steps.gaps").value(0))
            .andExpect(jsonPath("$.data.structureCheck.issues[?(@.code=='STEP_TIMESTAMP_GAP')]").doesNotExist())
            .andExpect(jsonPath("$.data.reviewRecords[0].action").value("SUBMIT"))

        mockMvc.perform(get("/api/admin/reviews/${pending.tutorialId}/structure-check").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.parsedSteps[0].contentStats.codeBlockCount").value(1))

        mockMvc.perform(get("/api/admin/reviews/${pending.tutorialId}/records").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data[0].actor.username").value(admin.username))
            .andExpect(jsonPath("$.data[0].createdAt").isNotEmpty)
    }

    @Test
    fun adminReviewShouldValidateParametersAndDetailResourceState() {
        val admin = user("admin", UserRole.ADMIN)
        val creator = user("creator", UserRole.CREATOR)
        val broken = seedReviewTutorial(admin, creator, "PENDING_REVIEW", "Broken", playbackReady = false, readyForList = false)
        val processing = seedReviewTutorial(admin, creator, "PENDING_REVIEW", "Processing", videoStatus = "PROCESSING", readyForList = false)

        mockMvc.perform(get("/api/admin/reviews?page=0").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.PARAM_INVALID))

        mockMvc.perform(get("/api/admin/reviews?reviewStatus=DRAFT").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.PARAM_INVALID))

        mockMvc.perform(get("/api/admin/reviews/${broken.tutorialId}").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.RESOURCE_NOT_READY))

        mockMvc.perform(get("/api/admin/reviews/${processing.tutorialId}").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.RESOURCE_PROCESSING))
    }

    @Test
    fun adminReviewStructureCheckShouldReportOverlapWithoutTimestampOverlapStatus() {
        val admin = user("admin", UserRole.ADMIN)
        val creator = user("creator", UserRole.CREATOR)
        val tutorial = seedReviewTutorial(admin, creator, "PENDING_REVIEW", "Overlap", markdown = OVERLAP_MARKDOWN)

        mockMvc.perform(get("/api/admin/reviews/${tutorial.tutorialId}/structure-check").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.steps.overlapped").value(1))
            .andExpect(jsonPath("$.data.issues[?(@.code=='STEP_TIME_OVERLAP')]").exists())
            .andExpect(jsonPath("$.data.parsedSteps[1].timestamp.status").value("PARSED"))
    }

    @Test
    fun adminReviewStructureCheckShouldAllowAdjacentAndDistantSteps() {
        val admin = user("admin", UserRole.ADMIN)
        val creator = user("creator", UserRole.CREATOR)
        val tutorial = seedReviewTutorial(admin, creator, "PENDING_REVIEW", "Adjacent", markdown = ADJACENT_AND_DISTANT_MARKDOWN)

        mockMvc.perform(get("/api/admin/reviews/${tutorial.tutorialId}/structure-check").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.steps.overlapped").value(0))
            .andExpect(jsonPath("$.data.steps.gaps").value(0))
            .andExpect(jsonPath("$.data.issues[?(@.code=='STEP_TIME_OVERLAP')]").doesNotExist())
            .andExpect(jsonPath("$.data.issues[?(@.code=='STEP_TIMESTAMP_GAP')]").doesNotExist())
    }

    @Test
    fun adminCanDelistAndRestorePublishedTutorialWithoutReviewRecords() {
        val admin = user("admin", UserRole.ADMIN)
        val creator = user("creator", UserRole.CREATOR)
        val published = seedReviewTutorial(admin, creator, "APPROVED", "Delist Me")
        val recordsBefore = reviewRecordsMapper.listByTutorialId(published.tutorialId).size

        mockMvc.perform(
            post("/api/admin/tutorials/${published.tutorialId}/delist")
                .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"reason":"policy"}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.status").value("DELETED"))
            .andExpect(jsonPath("$.data.reviewStatus").value("APPROVED"))
            .andExpect(jsonPath("$.data.deletedAt").isNotEmpty)
            .andExpect(jsonPath("$.data.canRestore").value(true))

        assertThat(tutorialsMapper.findById(published.tutorialId)?.status).isEqualTo("DELETED")
        assertThat(reviewRecordsMapper.listByTutorialId(published.tutorialId)).hasSize(recordsBefore)

        mockMvc.perform(get("/api/admin/reviews/overview").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.delistedCount").value(greaterThanOrEqualTo(1)))

        mockMvc.perform(get("/api/admin/reviews?view=DELISTED").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.items[0].id").value(published.tutorialId))
            .andExpect(jsonPath("$.data.items[0].status").value("DELETED"))
            .andExpect(jsonPath("$.data.items[0].reviewStatus").value("APPROVED"))
            .andExpect(jsonPath("$.data.items[0].deletedAt").isNotEmpty)
            .andExpect(jsonPath("$.data.items[0].canRestore").value(true))

        mockMvc.perform(get("/api/admin/reviews/${published.tutorialId}").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.tutorial.id").value(published.tutorialId))
            .andExpect(jsonPath("$.data.tutorial.status").value("DELETED"))
            .andExpect(jsonPath("$.data.tutorial.reviewStatus").value("APPROVED"))
            .andExpect(jsonPath("$.data.tutorial.deletedAt").isNotEmpty)
            .andExpect(jsonPath("$.data.tutorial.canRestore").value(true))

        mockMvc.perform(get("/api/admin/reviews/${published.tutorialId}/records").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data[0].action").value("SUBMIT"))

        mockMvc.perform(get("/api/tutorials/${published.tutorialId}/workspace"))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.NOT_FOUND))

        mockMvc.perform(get("/api/tutorials/${published.tutorialId}/workspace").header(HttpHeaders.AUTHORIZATION, bearer(creator)))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.NOT_FOUND))

        mockMvc.perform(post("/api/admin/tutorials/${published.tutorialId}/restore").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.status").value("PUBLISHED"))
            .andExpect(jsonPath("$.data.reviewStatus").value("APPROVED"))
            .andExpect(jsonPath("$.data.deletedAt").isEmpty)
            .andExpect(jsonPath("$.data.canRestore").value(false))

        assertThat(tutorialsMapper.findById(published.tutorialId)?.status).isEqualTo("PUBLISHED")
        assertThat(tutorialsMapper.findById(published.tutorialId)?.reviewStatus).isEqualTo("APPROVED")
        assertThat(tutorialsMapper.findById(published.tutorialId)?.deletedAt).isNull()
        assertThat(reviewRecordsMapper.listByTutorialId(published.tutorialId)).hasSize(recordsBefore)
        assertThat(reviewRecordsMapper.listByTutorialId(published.tutorialId).map { it.action })
            .containsOnly("SUBMIT")

        mockMvc.perform(get("/api/admin/reviews?view=DELISTED").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.items[?(@.id == ${published.tutorialId})]").doesNotExist())
    }

    @Test
    fun adminDelistShouldHideProfileRecordsAndRestoreShouldRevealThem() {
        val admin = user("profile_admin", UserRole.ADMIN)
        val creator = user("profile_creator", UserRole.CREATOR)
        val viewer = user("profile_viewer", UserRole.USER)
        val published = seedReviewTutorial(admin, creator, "APPROVED", "Profile Delist Restore")
        val viewerToken = bearer(viewer)

        createProfileRecords(viewerToken, published.tutorialId)
        assertProfileContains(viewerToken, published.tutorialId, expectedTotal = 1)

        mockMvc.perform(post("/api/admin/tutorials/${published.tutorialId}/delist").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.status").value("DELETED"))
            .andExpect(jsonPath("$.data.reviewStatus").value("APPROVED"))
            .andExpect(jsonPath("$.data.deletedAt").isNotEmpty)

        assertProfileDoesNotContain(viewerToken, published.tutorialId, expectedTotal = 0)
        assertRecordsExist(viewer.id!!, published.tutorialId)
        mockMvc.perform(get("/api/tutorials/${published.tutorialId}/workspace").header(HttpHeaders.AUTHORIZATION, bearer(creator)))
            .andExpect(status().isNotFound)

        mockMvc.perform(post("/api/admin/tutorials/${published.tutorialId}/restore").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.status").value("PUBLISHED"))
            .andExpect(jsonPath("$.data.reviewStatus").value("APPROVED"))
            .andExpect(jsonPath("$.data.deletedAt").isEmpty)

        assertProfileContains(viewerToken, published.tutorialId, expectedTotal = 1)
        mockMvc.perform(get("/api/tutorials/${published.tutorialId}/workspace").header(HttpHeaders.AUTHORIZATION, viewerToken))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.tutorial.id").value(published.tutorialId))
    }

    @Test
    fun adminDelistAndRestoreShouldValidatePermissionAndState() {
        val admin = user("admin", UserRole.ADMIN)
        val normal = user("normal", UserRole.USER)
        val creator = user("creator", UserRole.CREATOR)
        val published = seedReviewTutorial(admin, creator, "APPROVED", "Delist Guard")
        val pending = seedReviewTutorial(admin, creator, "PENDING_REVIEW", "Pending Guard")

        mockMvc.perform(post("/api/admin/tutorials/${published.tutorialId}/delist").header(HttpHeaders.AUTHORIZATION, bearer(normal)))
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.FORBIDDEN))

        mockMvc.perform(post("/api/admin/tutorials/${pending.tutorialId}/delist").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.STATUS_INVALID))

        contentJdbc.update("UPDATE videos SET playback_url = NULL WHERE id = ?", published.videoId)
        contentJdbc.update("UPDATE tutorials SET status = 'DELETED', review_status = 'APPROVED', deleted_at = CURRENT_TIMESTAMP WHERE id = ?", published.tutorialId)

        mockMvc.perform(post("/api/admin/tutorials/${published.tutorialId}/restore").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.RESOURCE_NOT_READY))

        val videoOnlySource = seedReviewTutorial(admin, creator, "APPROVED", "Video Source Only")
        contentJdbc.update("UPDATE tutorials SET source_url = NULL, public_source_url = NULL, status = 'DELETED', review_status = 'APPROVED', deleted_at = CURRENT_TIMESTAMP WHERE id = ?", videoOnlySource.tutorialId)

        mockMvc.perform(post("/api/admin/tutorials/${videoOnlySource.tutorialId}/restore").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.RESOURCE_NOT_READY))
    }

    private fun seedReviewTutorial(
        admin: User,
        creator: User,
        reviewStatus: String,
        title: String,
        videoStatus: String = "READY",
        playbackReady: Boolean = true,
        readyForList: Boolean = true,
        markdown: String = MARKDOWN,
    ): SeededReview {
        val unique = "${title.lowercase().replace(" ", "-")}-${System.nanoTime()}"
        val community = communityFactory.createCommunity("Review $unique", "review-$unique", admin.id!!)
        val sourceUrl = "/file/private/tutorials/$unique/source/tutorial.md"
        val tutorial = Tutorials(communityId = community.id!!, authorUserId = creator.id!!, title = title, summary = "Summary $title", reviewStatus = reviewStatus)
        tutorialsMapper.insert(tutorial)
        val tutorialId = tutorial.id!!
        contentJdbc.update(
            "UPDATE tutorials SET source_url = ?, status = ?, review_status = ? WHERE id = ?",
            sourceUrl,
            if (reviewStatus == "APPROVED") "PUBLISHED" else "DRAFT",
            reviewStatus,
            tutorialId,
        )
        resourcesMapper.insert(
            Resources(
                url = sourceUrl,
                resourceType = "TUTORIAL_SOURCE",
                ownerType = "TUTORIAL",
                ownerId = tutorialId,
                fileName = "tutorial.md",
                contentType = "text/markdown",
                sizeBytes = 10,
                sha256 = "sha",
                visibility = "PRIVATE",
                status = "READY",
                createdBy = creator.id!!,
            )
        )
        storageObjectClient.putText(sourceUrl, "text/markdown", markdown)
        val video = Videos(tutorialId = tutorialId, sourceUrl = "/file/private/videos/$unique/raw.mp4", status = videoStatus)
        videosMapper.insert(video)
        val videoId = video.id!!
        tutorialsMapper.updatePrimaryVideo(tutorialId, videoId)
        if (playbackReady) {
            contentJdbc.update(
                "UPDATE videos SET playback_url = ?, poster_url = ?, duration_ms = 30000, status = ? WHERE id = ?",
                "/file/public/videos/$videoId/hls/master.m3u8",
                "/file/public/videos/$videoId/poster.jpg",
                videoStatus,
                videoId,
            )
        }
        if (readyForList) {
            contentJdbc.update(
                "INSERT INTO video_tracks (video_id, language, label, kind, vtt_url, status, is_default) VALUES (?, 'zh-CN', 'Chinese', 'SUBTITLE', ?, 'READY', true)",
                videoId,
                "/file/private/videos/$videoId/subtitles/zh.vtt",
            )
        }
        reviewRecordsMapper.insert(TutorialReviewRecords(tutorialId = tutorialId, communityId = community.id!!, actorUserId = admin.id!!, action = "SUBMIT"))
        return SeededReview(tutorialId, videoId)
    }

    private fun user(prefix: String, role: UserRole): User {
        val unique = System.nanoTime()
        return authFactory.createUserWithPassword(
            username = "${prefix}_$unique",
            nickname = "$prefix Nick",
            email = "$prefix$unique@test.com",
            password = "123456",
            role = role.name,
        )
    }

    private fun bearer(user: User): String = tokenHelper.bearer(tokenHelper.createAccessToken(user, 3600))

    private fun createProfileRecords(token: String, tutorialId: Long) {
        mockMvc.perform(post("/api/tutorials/$tutorialId/save").header(HttpHeaders.AUTHORIZATION, token))
            .andExpect(status().isOk)
        mockMvc.perform(post("/api/tutorials/$tutorialId/like").header(HttpHeaders.AUTHORIZATION, token))
            .andExpect(status().isOk)
        mockMvc.perform(
            patch("/api/tutorials/$tutorialId/progress")
                .header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"lastPositionMs":12000,"progressPercent":0.25,"currentStepIndex":1}"""),
        )
            .andExpect(status().isOk)
    }

    private fun assertProfileContains(token: String, tutorialId: Long, expectedTotal: Int) {
        mockMvc.perform(get("/api/profile/saves").header(HttpHeaders.AUTHORIZATION, token))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.total").value(expectedTotal))
            .andExpect(jsonPath("$.data.items[?(@.tutorialId == $tutorialId)]").exists())
        mockMvc.perform(get("/api/profile/likes").header(HttpHeaders.AUTHORIZATION, token))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.total").value(expectedTotal))
            .andExpect(jsonPath("$.data.items[?(@.tutorialId == $tutorialId)]").exists())
        mockMvc.perform(get("/api/profile/learning").header(HttpHeaders.AUTHORIZATION, token))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.total").value(expectedTotal))
            .andExpect(jsonPath("$.data.items[?(@.tutorialId == $tutorialId)]").exists())
        mockMvc.perform(get("/api/profile").header(HttpHeaders.AUTHORIZATION, token))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.stats.savedTutorialCount").value(expectedTotal))
            .andExpect(jsonPath("$.data.stats.likedTutorialCount").value(expectedTotal))
            .andExpect(jsonPath("$.data.stats.learningCount").value(expectedTotal))
    }

    private fun assertProfileDoesNotContain(token: String, tutorialId: Long, expectedTotal: Int) {
        mockMvc.perform(get("/api/profile/saves").header(HttpHeaders.AUTHORIZATION, token))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.total").value(expectedTotal))
            .andExpect(jsonPath("$.data.items[?(@.tutorialId == $tutorialId)]").doesNotExist())
        mockMvc.perform(get("/api/profile/likes").header(HttpHeaders.AUTHORIZATION, token))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.total").value(expectedTotal))
            .andExpect(jsonPath("$.data.items[?(@.tutorialId == $tutorialId)]").doesNotExist())
        mockMvc.perform(get("/api/profile/learning").header(HttpHeaders.AUTHORIZATION, token))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.total").value(expectedTotal))
            .andExpect(jsonPath("$.data.items[?(@.tutorialId == $tutorialId)]").doesNotExist())
        mockMvc.perform(get("/api/profile").header(HttpHeaders.AUTHORIZATION, token))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.stats.savedTutorialCount").value(expectedTotal))
            .andExpect(jsonPath("$.data.stats.likedTutorialCount").value(expectedTotal))
            .andExpect(jsonPath("$.data.stats.learningCount").value(expectedTotal))
    }

    private fun assertRecordsExist(userId: Long, tutorialId: Long) {
        assertThat(recordJdbc.queryForObject("SELECT COUNT(1) FROM saves WHERE user_id = ? AND tutorial_id = ?", Long::class.java, userId, tutorialId)).isEqualTo(1)
        assertThat(recordJdbc.queryForObject("SELECT COUNT(1) FROM likes WHERE user_id = ? AND tutorial_id = ?", Long::class.java, userId, tutorialId)).isEqualTo(1)
        assertThat(recordJdbc.queryForObject("SELECT COUNT(1) FROM user_tutorial_progress WHERE user_id = ? AND tutorial_id = ?", Long::class.java, userId, tutorialId)).isEqualTo(1)
    }

    private data class SeededReview(val tutorialId: Long, val videoId: Long)

    private companion object {
        val MARKDOWN = """
            ---
            00:00:00.000 - 00:00:01.000
            >- Intro brief <-
            ---
            ## Step 1
            ```kotlin
            println("hi")
            ```
            ---
            00:00:10.000 - 00:00:12.000
            ---
            ## Step 2
            ![img](/a.png)
            [link](/b)
        """.trimIndent()
        val OVERLAP_MARKDOWN = """
            ---
            00:00:00.000 - 00:00:10.000
            >- Intro brief <-
            ---
            ## Step 1
            First.
            ---
            00:00:05.000 - 00:00:12.000
            >- Overlap brief <-
            ---
            ## Step 2
            Second.
        """.trimIndent()
        val ADJACENT_AND_DISTANT_MARKDOWN = """
            ---
            00:00:00.000 - 00:00:05.000
            >- First brief <-
            ---
            ## Step 1
            First.
            ---
            00:00:05.000 - 00:00:10.000
            >- Second brief <-
            ---
            ## Step 2
            Second.
            ---
            00:00:30.000 - 00:00:40.000
            >- Third brief <-
            ---
            ## Step 3
            Third.
        """.trimIndent()
    }
}
