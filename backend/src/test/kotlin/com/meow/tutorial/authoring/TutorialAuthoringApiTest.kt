package com.meow.tutorial.authoring

import com.fasterxml.jackson.databind.ObjectMapper
import com.meow.auth.entity.User
import com.meow.auth.fixture.AuthTestDataFactory
import com.meow.common.exception.ApiErrorCodes
import com.meow.common.support.TestTokenHelper
import com.meow.common.util.TestSql
import com.meow.community.fixture.CommunityTestDataFactory
import com.meow.credential.dto.IssueResourceCredentialRequest
import com.meow.credential.dto.SignedCredentialResponse
import com.meow.credential.service.CredentialService
import com.meow.gateway.internal.mapper.content.TutorialReviewRecordsMapper
import com.meow.gateway.internal.mapper.content.TutorialsMapper
import com.meow.gateway.internal.mapper.content.VideosMapper
import com.meow.media.client.MediaClient
import com.meow.media.client.dto.MediaObjectRef
import com.meow.media.client.dto.MediaOutputRef
import com.meow.media.client.dto.SubmitMediaPipelineCommand
import com.meow.media.client.dto.SubmitMediaPipelineResult
import com.meow.media.pipeline.MediaPipelineStatus
import com.meow.oss.mapper.ObjectMetaDataMapper
import com.meow.resource.dto.StorageObjectHead
import com.meow.resource.service.StorageHeadClient
import com.meow.resource.service.StorageObjectClient
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.`when`
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.mock.mockito.MockBean
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.jdbc.Sql
import org.springframework.test.context.jdbc.Sql.ExecutionPhase
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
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
class TutorialAuthoringApiTest {
    @Autowired private lateinit var mockMvc: MockMvc
    @Autowired private lateinit var objectMapper: ObjectMapper
    @Autowired private lateinit var tokenHelper: TestTokenHelper
    @Autowired private lateinit var authFactory: AuthTestDataFactory
    @Autowired private lateinit var communityFactory: CommunityTestDataFactory
    @Autowired private lateinit var tutorialsMapper: TutorialsMapper
    @Autowired private lateinit var videosMapper: VideosMapper
    @Autowired private lateinit var reviewRecordsMapper: TutorialReviewRecordsMapper
    @Autowired private lateinit var objectMetaDataMapper: ObjectMetaDataMapper
    @Autowired @Qualifier("identityJdbcTemplate") private lateinit var identityJdbc: JdbcTemplate
    @Autowired @Qualifier("contentJdbcTemplate") private lateinit var contentJdbc: JdbcTemplate

    @MockBean private lateinit var storageHeadClient: StorageHeadClient
    @MockBean private lateinit var storageObjectClient: StorageObjectClient
    @MockBean private lateinit var credentialService: CredentialService
    @MockBean private lateinit var mediaClient: MediaClient

    @BeforeEach
    fun setupMocks() {
        `when`(credentialService.issueResourceCredential(anyCredentialRequest()))
            .thenReturn(SignedCredentialResponse("write-token", java.time.Instant.now().plusSeconds(900).epochSecond, "test-key"))
        `when`(
            storageObjectClient.putText(
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString(),
            ),
        ).thenReturn(StorageObjectHead(64, VALID_SHA256, "text/markdown"))
        `when`(
            storageObjectClient.readText(
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyLong(),
            ),
        ).thenReturn("---\n00:00:00.000 - 00:00:01.000\n---\n## Step 1\nDo it")
        `when`(mediaClient.submitPipeline(anySubmitCommand())).thenAnswer { invocation ->
            val command = invocation.getArgument<SubmitMediaPipelineCommand>(0)
            SubmitMediaPipelineResult(command.pipelineId, MediaPipelineStatus.QUEUED, true)
        }
    }

    @Test
    fun createDraftShouldValidateCommunityAndCreatePrimaryVideo() {
        val author = user("author")
        val community = communityFactory.createCommunity("Authoring Active", "authoring-active", author.id!!)
        val inactive = communityFactory.createCommunity("Authoring Old", "authoring-old", author.id!!)
        contentJdbc.update("UPDATE communities SET status = 'ARCHIVED' WHERE id = ?", inactive.id!!)

        mockMvc.perform(
            post("/api/tutorials")
                .header("Authorization", bearer(author))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"communityId":${community.id},"title":" "}"""),
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.PARAM_INVALID))

        mockMvc.perform(
            post("/api/tutorials")
                .header("Authorization", bearer(author))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"communityId":999999,"title":"Draft","summary":"Hello"}"""),
        )
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.NOT_FOUND))

        mockMvc.perform(
            post("/api/tutorials")
                .header("Authorization", bearer(author))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"communityId":${inactive.id},"title":"Draft","summary":"Hello"}"""),
        )
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.STATUS_INVALID))

        val json = mockMvc.perform(
            post("/api/tutorials")
                .header("Authorization", bearer(author))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"communityId":${community.id},"title":"Draft","summary":"Hello"}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.status").value("DRAFT"))
            .andExpect(jsonPath("$.data.reviewStatus").value("DRAFT"))
            .andExpect(jsonPath("$.data.primaryVideo.status").value("CREATED"))
            .andReturn()
            .response
            .contentAsString

        val data = objectMapper.readTree(json)["data"]
        val tutorial = tutorialsMapper.findById(data["id"].asLong())
        val video = videosMapper.findById(data["primaryVideo"]["id"].asLong())
        assertThat(tutorial?.primaryVideoId).isEqualTo(video?.id)
        assertThat(video?.status).isEqualTo("CREATED")
    }

    @Test
    fun createDraftShouldRequireAndTrimSummary() {
        val author = user("summary_author")
        val community = communityFactory.createCommunity("Authoring Summary", "authoring-summary", author.id!!)

        mockMvc.perform(
            post("/api/tutorials")
                .header("Authorization", bearer(author))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"communityId":${community.id},"title":"Draft"}"""),
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.PARAM_INVALID))

        mockMvc.perform(
            post("/api/tutorials")
                .header("Authorization", bearer(author))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"communityId":${community.id},"title":"Draft","summary":"   "}"""),
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.PARAM_INVALID))

        mockMvc.perform(
            post("/api/tutorials")
                .header("Authorization", bearer(author))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"communityId":${community.id},"title":"Draft","summary":"  hello  "}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.summary").value("hello"))
    }

    @Test
    fun patchDraftWithBlankSummaryShouldReturnParamInvalidAndKeepOriginal() {
        val author = user("patch_summary_author")
        val community = communityFactory.createCommunity("Authoring Patch Summary", "authoring-patch-summary", author.id!!)
        val tutorialId = createDraft(author, community.id!!)

        mockMvc.perform(
            patch("/api/tutorials/$tutorialId")
                .header("Authorization", bearer(author))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"summary":"   "}"""),
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.PARAM_INVALID))

        assertThat(tutorialsMapper.findById(tutorialId)?.summary).isEqualTo("Draft summary")
    }

    @Test
    fun updateAndListShouldEnforceAuthorAndFilterValidation() {
        val author = user("update_author")
        val other = user("update_other")
        val community = communityFactory.createCommunity("Authoring Update", "authoring-update", author.id!!)
        val tutorialId = createDraft(author, community.id!!)

        mockMvc.perform(
            patch("/api/tutorials/$tutorialId")
                .header("Authorization", bearer(other))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"title":"Nope"}"""),
        )
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.FORBIDDEN))

        mockMvc.perform(
            get("/api/me/tutorials?status=BAD")
                .header("Authorization", bearer(author)),
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.PARAM_INVALID))

        mockMvc.perform(
            get("/api/me/tutorials?status=DRAFT&reviewStatus=DRAFT&sort=UPDATED_DESC&page=1&size=20")
                .header("Authorization", bearer(author)),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.items[0].id").value(tutorialId))
            .andExpect(jsonPath("$.data.items[0].community.id").value(community.id!!))
            .andExpect(jsonPath("$.data.items[0].community.name").value(community.name))
            .andExpect(jsonPath("$.data.items[0].community.slug").value(community.slug))
            .andExpect(jsonPath("$.data.items[0].primaryVideo.id").exists())
            .andExpect(jsonPath("$.data.items[0].primaryVideo.playbackType").exists())
    }

    @Test
    fun submitRejectAndApproveShouldUseStrictReviewStateAndErrorCodes() {
        val author = user("flow_author")
        val admin = user("flow_admin").apply { role = "ADMIN" }
        val community = communityFactory.createCommunity("Authoring Flow", "authoring-flow", author.id!!)
        val tutorialId = createDraft(author, community.id!!)

        mockMvc.perform(post("/api/tutorials/$tutorialId/submit-review").header("Authorization", bearer(author)))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.PARAM_INVALID))

        uploadTutorialSource(author, tutorialId)
        mockMvc.perform(post("/api/tutorials/$tutorialId/submit-review").header("Authorization", bearer(author)))
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.RESOURCE_NOT_READY))

        mockMvc.perform(
            post("/api/tutorials/$tutorialId/review/reject")
                .header("Authorization", bearer(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"reason":"not pending"}"""),
        )
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.STATUS_INVALID))

        mockMvc.perform(post("/api/tutorials/$tutorialId/review/approve").header("Authorization", bearer(admin)))
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.STATUS_INVALID))

        val readyVideoId = uploadSourceVideo(author, tutorialId)
        contentJdbc.update(
            "UPDATE videos SET status = 'READY', playback_url = ?, poster_url = ?, duration_ms = 28433, width = 1920, height = 1080, media_completed_at = CURRENT_TIMESTAMP WHERE id = ?",
            "/file/public/videos/$readyVideoId/hls/master.m3u8",
            "/file/public/videos/$readyVideoId/poster/cover.jpg",
            readyVideoId,
        )
        mockMvc.perform(post("/api/tutorials/$tutorialId/submit-review").header("Authorization", bearer(author)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.id").value(tutorialId))
            .andExpect(jsonPath("$.data.reviewStatus").value("PENDING_REVIEW"))
            .andExpect(jsonPath("$.data.updatedAt").exists())
        assertThat(reviewRecordsMapper.countByTutorialIdAndAction(tutorialId, "SUBMIT")).isEqualTo(1)

        mockMvc.perform(get("/api/admin/reviews?view=PENDING_REVIEW&page=1&size=20").header("Authorization", bearer(admin)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.items[?(@.id == $tutorialId)]").exists())

        mockMvc.perform(get("/api/admin/reviews/overview").header("Authorization", bearer(admin)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.pendingCount").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)))

        mockMvc.perform(
            post("/api/tutorials/$tutorialId/review/reject")
                .header("Authorization", bearer(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"reason":" "}"""),
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.PARAM_INVALID))

        mockMvc.perform(
            post("/api/tutorials/$tutorialId/review/reject")
                .header("Authorization", bearer(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"reason":"needs changes"}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.id").value(tutorialId))
            .andExpect(jsonPath("$.data.reviewStatus").value("REJECTED"))
            .andExpect(jsonPath("$.data.rejectedReason").value("needs changes"))

        mockMvc.perform(delete("/api/tutorials/$tutorialId").header("Authorization", bearer(author)))
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.STATUS_INVALID))
            .andExpect(jsonPath("$.message").value("only draft or withdrawn tutorial can be deleted"))

        mockMvc.perform(post("/api/tutorials/$tutorialId/withdraw-review").header("Authorization", bearer(author)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.status").value("DRAFT"))
            .andExpect(jsonPath("$.data.reviewStatus").value("WITHDRAWN"))
        assertThat(reviewRecordsMapper.countByTutorialIdAndAction(tutorialId, "WITHDRAW")).isEqualTo(1)

        mockMvc.perform(delete("/api/tutorials/$tutorialId").header("Authorization", bearer(author)))
            .andExpect(status().isOk)
    }

    @Test
    fun pendingReviewShouldWithdrawToEditableDraft() {
        val author = user("pending_withdraw_author")
        val admin = user("pending_withdraw_admin").apply { role = "ADMIN" }
        val ids = publishReadyTutorial(author, admin, "Pending Withdraw Seed")

        mockMvc.perform(post("/api/tutorials/${ids.tutorialId}/withdraw-review").header("Authorization", bearer(author)))
            .andExpect(status().isOk)

        mockMvc.perform(post("/api/tutorials/${ids.tutorialId}/submit-review").header("Authorization", bearer(author)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.reviewStatus").value("PENDING_REVIEW"))

        mockMvc.perform(post("/api/tutorials/${ids.tutorialId}/withdraw-review").header("Authorization", bearer(author)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.status").value("DRAFT"))
            .andExpect(jsonPath("$.data.reviewStatus").value("WITHDRAWN"))
    }

    @Test
    fun approveShouldMapActiveMediaPipelineToResourceProcessing() {
        val author = user("active_author")
        val admin = user("active_admin").apply { role = "ADMIN" }
        val community = communityFactory.createCommunity("Authoring Active Pipeline", "authoring-active-pipeline", author.id!!)
        val tutorialId = createDraft(author, community.id!!)
        uploadTutorialSource(author, tutorialId)
        val videoId = uploadSourceVideo(author, tutorialId)
        contentJdbc.update(
            "UPDATE videos SET status = 'READY', playback_url = ?, poster_url = ?, duration_ms = 28433, width = 1920, height = 1080, media_completed_at = CURRENT_TIMESTAMP WHERE id = ?",
            "/file/public/videos/$videoId/hls/master.m3u8",
            "/file/public/videos/$videoId/poster/cover.jpg",
            videoId,
        )
        mockMvc.perform(post("/api/tutorials/$tutorialId/submit-review").header("Authorization", bearer(author)))
            .andExpect(status().isOk)

        contentJdbc.update(
            "INSERT INTO media_pipelines (pipeline_id, tutorial_id, video_id, source_url, output_prefix_url, status, submitted_by) VALUES (?, ?, ?, ?, ?, 'CREATED', ?)",
            "active-$tutorialId",
            tutorialId,
            videoId,
            "/file/private/videos/$videoId/raw/source.mp4",
            "/file/public/videos/$videoId/",
            admin.id!!,
        )

        mockMvc.perform(post("/api/tutorials/$tutorialId/review/approve").header("Authorization", bearer(admin)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.id").value(tutorialId))
            .andExpect(jsonPath("$.data.reviewStatus").value("APPROVED"))
            .andExpect(jsonPath("$.data.publishedAt").exists())
            .andExpect(jsonPath("$.data.videoStatus").value("READY"))
    }

    @Test
    fun uploadSessionsShouldBeLockedAfterPendingReview() {
        val author = user("lock_author")
        val community = communityFactory.createCommunity("Authoring Lock", "authoring-lock", author.id!!)
        val tutorialId = createDraft(author, community.id!!)
        uploadTutorialSource(author, tutorialId)
        val videoId = uploadSourceVideo(author, tutorialId)
        contentJdbc.update(
            "UPDATE videos SET status = 'READY', playback_url = ?, poster_url = ?, duration_ms = 1000, media_completed_at = CURRENT_TIMESTAMP WHERE id = ?",
            "/file/public/videos/$videoId/hls/master.m3u8",
            "/file/public/videos/$videoId/poster/cover.jpg",
            videoId,
        )
        mockMvc.perform(post("/api/tutorials/$tutorialId/submit-review").header("Authorization", bearer(author)))
            .andExpect(status().isOk)

        createUploadSessionShouldFail(author, tutorialSourcePayload(tutorialId, "locked.md"), ApiErrorCodes.STATUS_INVALID)
        createUploadSessionShouldFail(author, coverPayload(tutorialId), ApiErrorCodes.STATUS_INVALID)
        createUploadSessionShouldFail(author, sourceVideoPayload(tutorialId, "locked.mp4"), ApiErrorCodes.STATUS_INVALID)
        createUploadSessionShouldFail(author, subtitlePayload(videoId), ApiErrorCodes.STATUS_INVALID)
    }

    @Test
    fun publishedApprovedTutorialShouldRequireWithdrawReviewBeforeTitleIsSaved() {
        val author = user("published_edit_author")
        val admin = user("published_edit_admin").apply { role = "ADMIN" }
        val ids = publishReadyTutorial(author, admin, "Published Title Save")

        mockMvc.perform(
            patch("/api/tutorials/${ids.tutorialId}")
                .header("Authorization", bearer(author))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"title":"Edited Published Title","summary":"Edited summary"}"""),
        )
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.STATUS_INVALID))

        mockMvc.perform(post("/api/tutorials/${ids.tutorialId}/withdraw-review").header("Authorization", bearer(author)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.status").value("DRAFT"))
            .andExpect(jsonPath("$.data.reviewStatus").value("WITHDRAWN"))
            .andExpect(jsonPath("$.data.publishedAt").isEmpty)

        mockMvc.perform(
            patch("/api/tutorials/${ids.tutorialId}")
                .header("Authorization", bearer(author))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"title":"Edited Published Title","summary":"Edited summary"}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.title").value("Edited Published Title"))
            .andExpect(jsonPath("$.data.status").value("DRAFT"))
            .andExpect(jsonPath("$.data.reviewStatus").value("WITHDRAWN"))

        val updated = tutorialsMapper.findById(ids.tutorialId)
        assertThat(updated?.publishedAt).isNull()
        assertThat(tutorialsMapper.countPublishedCandidates("Edited Published Title")).isZero()
    }

    @Test
    fun withdrawToDraftShouldResetPublishedTutorialAndHidePublicWorkspace() {
        val author = user("withdraw_author")
        val admin = user("withdraw_admin").apply { role = "ADMIN" }
        val ids = publishReadyTutorial(author, admin, "Withdraw Explicit")

        mockMvc.perform(post("/api/me/tutorials/${ids.tutorialId}/withdraw-to-draft").header("Authorization", bearer(author)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.status").value("DRAFT"))
            .andExpect(jsonPath("$.data.reviewStatus").value("DRAFT"))
            .andExpect(jsonPath("$.data.publishedAt").isEmpty)

        val updated = tutorialsMapper.findById(ids.tutorialId)
        assertThat(updated?.status).isEqualTo("DRAFT")
        assertThat(updated?.reviewStatus).isEqualTo("DRAFT")
        assertThat(updated?.publishedAt).isNull()

        mockMvc.perform(get("/api/tutorials/${ids.tutorialId}/workspace"))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.NOT_FOUND))

        mockMvc.perform(get("/api/tutorials/${ids.tutorialId}/workspace").header("Authorization", bearer(author)))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.NOT_FOUND))

        mockMvc.perform(get("/api/me/tutorials/${ids.tutorialId}/preview-workspace").header("Authorization", bearer(author)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.tutorial.id").value(ids.tutorialId))
            .andExpect(jsonPath("$.data.tutorial.status").value("DRAFT"))
            .andExpect(jsonPath("$.data.tutorial.reviewStatus").value("DRAFT"))

        mockMvc.perform(get("/api/me/tutorials?status=DRAFT").header("Authorization", bearer(author)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.items[?(@.id == ${ids.tutorialId})]").exists())
    }

    @Test
    fun authoringListShouldHideAdminDelistedTutorials() {
        val author = user("delisted_author")
        val admin = user("delisted_admin").apply { role = "ADMIN" }
        val ids = publishReadyTutorial(author, admin, "Admin Delisted Hidden")

        mockMvc.perform(post("/api/admin/tutorials/${ids.tutorialId}/delist").header("Authorization", bearer(admin)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.status").value("DELETED"))
            .andExpect(jsonPath("$.data.reviewStatus").value("APPROVED"))
            .andExpect(jsonPath("$.data.deletedAt").isNotEmpty)

        mockMvc.perform(get("/api/me/tutorials").header("Authorization", bearer(author)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.items[?(@.id == ${ids.tutorialId})]").doesNotExist())

        mockMvc.perform(get("/api/me/tutorials?status=DRAFT").header("Authorization", bearer(author)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.items[?(@.id == ${ids.tutorialId})]").doesNotExist())

        mockMvc.perform(get("/api/me/tutorials?status=PUBLISHED").header("Authorization", bearer(author)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.items[?(@.id == ${ids.tutorialId})]").doesNotExist())
    }

    @Test
    fun delistAliasShouldWithdrawToDraftAndBannedAuthorShouldBeBlocked() {
        val author = user("withdraw_alias_author")
        val admin = user("withdraw_alias_admin").apply { role = "ADMIN" }
        val ids = publishReadyTutorial(author, admin, "Withdraw Alias")

        mockMvc.perform(post("/api/me/tutorials/${ids.tutorialId}/delist").header("Authorization", bearer(author)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.status").value("DRAFT"))
            .andExpect(jsonPath("$.data.reviewStatus").value("DRAFT"))

        val banned = authFactory.createUserWithPassword("banned_author_${System.nanoTime()}", "Banned", "banned${System.nanoTime()}@test.com", "123456", status = "BANNED")
        val community = communityFactory.createCommunity("Banned Authoring", "banned-authoring-${System.nanoTime()}", banned.id!!)

        mockMvc.perform(
            post("/api/tutorials")
                .header("Authorization", bearer(banned))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"communityId":${community.id},"title":"Blocked","summary":"Blocked"}"""),
        )
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.USER_STATUS_INVALID))
    }

    @Test
    fun publishedApprovedTutorialShouldRequireWithdrawReviewBeforeSourceIsSaved() {
        val author = user("published_source_author")
        val admin = user("published_source_admin").apply { role = "ADMIN" }
        val ids = publishReadyTutorial(author, admin, "Published Source Save")

        mockMvc.perform(
            put("/api/me/tutorials/${ids.tutorialId}/source")
                .header("Authorization", bearer(author))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"content":"## Step 1\n[00:00 - 00:01]\nUpdated"}"""),
        )
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.STATUS_INVALID))

        mockMvc.perform(post("/api/tutorials/${ids.tutorialId}/withdraw-review").header("Authorization", bearer(author)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.status").value("DRAFT"))
            .andExpect(jsonPath("$.data.reviewStatus").value("WITHDRAWN"))

        mockMvc.perform(
            put("/api/me/tutorials/${ids.tutorialId}/source")
                .header("Authorization", bearer(author))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"content":"## Step 1\n[00:00 - 00:01]\nUpdated"}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.sourceUrl").value("/file/private/tutorials/${ids.tutorialId}/source/tutorial.md"))

        val updated = tutorialsMapper.findById(ids.tutorialId)
        assertThat(updated?.status).isEqualTo("DRAFT")
        assertThat(updated?.reviewStatus).isEqualTo("WITHDRAWN")
    }

    @Test
    fun publishedApprovedTutorialShouldRequireWithdrawReviewBeforeVideoOrCoverUpload() {
        val author = user("published_upload_author")
        val admin = user("published_upload_admin").apply { role = "ADMIN" }
        val ids = publishReadyTutorial(author, admin, "Published Upload Save")

        createUploadSessionShouldFail(author, sourceVideoPayload(ids.tutorialId, "replacement.mp4"), ApiErrorCodes.STATUS_INVALID)
        createUploadSessionShouldFail(author, coverPayload(ids.tutorialId), ApiErrorCodes.STATUS_INVALID)

        mockMvc.perform(post("/api/tutorials/${ids.tutorialId}/withdraw-review").header("Authorization", bearer(author)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.status").value("DRAFT"))
            .andExpect(jsonPath("$.data.reviewStatus").value("WITHDRAWN"))

        val replacement = createUploadSession(author, sourceVideoPayload(ids.tutorialId, "replacement.mp4"))
        completeUpload(author, replacement["uploadSessionId"].asText(), replacement["uploadUrl"].asText(), StorageObjectHead(123, VALID_SHA256, "video/mp4"))

        val video = videosMapper.findById(ids.videoId)
        val tutorialAfterVideo = tutorialsMapper.findById(ids.tutorialId)
        assertThat(tutorialAfterVideo?.status).isEqualTo("DRAFT")
        assertThat(tutorialAfterVideo?.reviewStatus).isEqualTo("WITHDRAWN")
        assertThat(video?.status).isEqualTo("UPLOADED")
        assertThat(video?.playbackUrl).isNull()
        assertThat(video?.posterUrl).isNull()
        assertThat(video?.durationMs).isNull()
        assertThat(video?.width).isNull()
        assertThat(video?.height).isNull()
        assertThat(video?.mediaCompletedAt).isNull()
    }

    @Test
    fun publishedApprovedTutorialShouldRequireSaveBeforeSubmitAndAllowSubmitAfterSave() {
        val author = user("published_submit_author")
        val admin = user("published_submit_admin").apply { role = "ADMIN" }
        val ids = publishReadyTutorial(author, admin, "Published Submit Save")

        mockMvc.perform(post("/api/tutorials/${ids.tutorialId}/submit-review").header("Authorization", bearer(author)))
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.STATUS_INVALID))

        mockMvc.perform(
            patch("/api/tutorials/${ids.tutorialId}")
                .header("Authorization", bearer(author))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"summary":"Ready to resubmit"}"""),
        )
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.STATUS_INVALID))

        mockMvc.perform(post("/api/tutorials/${ids.tutorialId}/withdraw-review").header("Authorization", bearer(author)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.status").value("DRAFT"))
            .andExpect(jsonPath("$.data.reviewStatus").value("WITHDRAWN"))

        mockMvc.perform(
            patch("/api/tutorials/${ids.tutorialId}")
                .header("Authorization", bearer(author))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"summary":"Ready to resubmit"}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.status").value("DRAFT"))
            .andExpect(jsonPath("$.data.reviewStatus").value("WITHDRAWN"))

        mockMvc.perform(post("/api/tutorials/${ids.tutorialId}/submit-review").header("Authorization", bearer(author)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.status").value("DRAFT"))
            .andExpect(jsonPath("$.data.reviewStatus").value("PENDING_REVIEW"))
    }

    @Test
    fun publishedApprovedTutorialShouldStillRejectNonAuthorAndRequireAdminWithdrawBeforeEdit() {
        val author = user("published_owner")
        val other = user("published_other")
        val admin = user("published_admin").apply { role = "ADMIN" }
        val ids = publishReadyTutorial(author, admin, "Published Admin Edit")

        mockMvc.perform(
            patch("/api/tutorials/${ids.tutorialId}")
                .header("Authorization", bearer(other))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"title":"Forbidden edit"}"""),
        )
            .andExpect(status().isForbidden)

        mockMvc.perform(
            patch("/api/tutorials/${ids.tutorialId}")
                .header("Authorization", bearer(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"title":"Admin edited"}"""),
        )
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.STATUS_INVALID))

        mockMvc.perform(post("/api/tutorials/${ids.tutorialId}/withdraw-review").header("Authorization", bearer(admin)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.status").value("DRAFT"))
            .andExpect(jsonPath("$.data.reviewStatus").value("WITHDRAWN"))

        mockMvc.perform(
            patch("/api/tutorials/${ids.tutorialId}")
                .header("Authorization", bearer(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"title":"Admin edited"}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.status").value("DRAFT"))
            .andExpect(jsonPath("$.data.reviewStatus").value("WITHDRAWN"))
            .andExpect(jsonPath("$.data.title").value("Admin edited"))
    }

    @Test
    fun putSourceShouldPrecheckAuthorBeforeWritingStorageObject() {
        val author = user("source_author")
        val other = user("source_other")
        val community = communityFactory.createCommunity("Authoring Source Guard", "authoring-source-guard", author.id!!)
        val tutorialId = createDraft(author, community.id!!)

        mockMvc.perform(
            put("/api/me/tutorials/$tutorialId/source")
                .header("Authorization", bearer(other))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"content":"## Bad\n[00:00 - 00:01]\nNope"}"""),
        )
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.FORBIDDEN))

        assertThat(tutorialsMapper.findById(tutorialId)?.sourceUrl).isNull()
        assertThat(storageObjectCount("private", "tutorials/$tutorialId/source/tutorial.md")).isZero()
    }

    @Test
    fun putSourceShouldPrecheckReviewStatusBeforeReplacingStorageObject() {
        val author = user("source_lock_author")
        val community = communityFactory.createCommunity("Authoring Source Lock", "authoring-source-lock", author.id!!)
        val tutorialId = createDraft(author, community.id!!)
        val originalContent = "## Step 1\n[00:00 - 00:01]\nOriginal"
        putTutorialSource(author, tutorialId, originalContent)
        val videoId = uploadSourceVideo(author, tutorialId)
        contentJdbc.update(
            "UPDATE videos SET status = 'READY', playback_url = ?, poster_url = ?, duration_ms = 1000, media_completed_at = CURRENT_TIMESTAMP WHERE id = ?",
            "/file/public/videos/$videoId/hls/master.m3u8",
            "/file/public/videos/$videoId/poster/cover.jpg",
            videoId,
        )
        mockMvc.perform(post("/api/tutorials/$tutorialId/submit-review").header("Authorization", bearer(author)))
            .andExpect(status().isOk)

        mockMvc.perform(
            put("/api/me/tutorials/$tutorialId/source")
                .header("Authorization", bearer(author))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"content":"## Step 1\n[00:00 - 00:01]\nReplacement"}"""),
        )
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.STATUS_INVALID))

        org.mockito.Mockito.verify(storageObjectClient, org.mockito.Mockito.times(1)).putText(
            org.mockito.ArgumentMatchers.anyString(),
            org.mockito.ArgumentMatchers.anyString(),
            org.mockito.ArgumentMatchers.anyString(),
        )
    }

    @Test
    fun validateSourceShouldRejectMalformedTimestampBrackets() {
        val author = user("validate_bad_timestamp")
        val community = communityFactory.createCommunity("Authoring Bad Timestamp", "authoring-bad-timestamp", author.id!!)
        val tutorialId = createDraft(author, community.id!!)
        val content = objectMapper.writeValueAsString("## Step 1\n[00:00-]\nBad cue")

        mockMvc.perform(
            post("/api/me/tutorials/$tutorialId/source/validate")
                .header("Authorization", bearer(author))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"content":$content}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.valid").value(false))
            .andExpect(jsonPath("$.data.hints").exists())
            .andExpect(jsonPath("$.data.errors[0].code").value("TIMESTAMP_FORMAT_INVALID"))
            .andExpect(jsonPath("$.data.errors[0].message").exists())
            .andExpect(jsonPath("$.data.errors[0].stepIndex").hasJsonPath())
            .andExpect(jsonPath("$.data.errors[0].line").value(2))
            .andExpect(jsonPath("$.data.errors[0].severity").value("ERROR"))
    }

    @Test
    fun validateSourceShouldAllowMarkdownLinksAndWarnWhenVideoIsNotReady() {
        val author = user("validate_link")
        val community = communityFactory.createCommunity("Authoring Link", "authoring-link", author.id!!)
        val tutorialId = createDraft(author, community.id!!)
        val content = objectMapper.writeValueAsString("## Step 1\n[00:00 - 00:01]\nRead [OpenAI](https://openai.com).")

        mockMvc.perform(
            post("/api/me/tutorials/$tutorialId/source/validate")
                .header("Authorization", bearer(author))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"content":$content}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.valid").value(true))
            .andExpect(jsonPath("$.data.errors").isEmpty())
            .andExpect(jsonPath("$.data.hints[0].code").value("VIDEO_NOT_READY"))
            .andExpect(jsonPath("$.data.warnings[0].code").value("VIDEO_NOT_READY"))
    }

    @Test
    fun validateSourceShouldAcceptMetadataBlockTimestampAndKeepLegacyBracketCompatibility() {
        val author = user("validate_meta")
        val community = communityFactory.createCommunity("Authoring Metadata", "authoring-metadata", author.id!!)
        val tutorialId = createDraft(author, community.id!!)
        val metadataContent = objectMapper.writeValueAsString(
            """
            ---
            00:00:00.000 - 00:00:01.000
            >- Intro brief <-
            ---
            ## Step 1
            Hello
            """.trimIndent(),
        )

        mockMvc.perform(
            post("/api/me/tutorials/$tutorialId/source/validate")
                .header("Authorization", bearer(author))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"content":$metadataContent}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.valid").value(true))
            .andExpect(jsonPath("$.data.stepCount").value(1))
            .andExpect(jsonPath("$.data.errors").isEmpty())

        val zeroLengthContent = objectMapper.writeValueAsString(
            """
            # 标题

            ---
            元信息
            00:00:00.000 - 00:00:00.000
            >- 第一步省流部分 <-
            ---

            ## 第一步
            当前教程暂未填写详细文本内容，你可以在这里补充操作步骤、说明或要点。
            """.trimIndent(),
        )
        mockMvc.perform(
            post("/api/me/tutorials/$tutorialId/source/validate")
                .header("Authorization", bearer(author))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"content":$zeroLengthContent}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.valid").value(true))
            .andExpect(jsonPath("$.data.errors").isEmpty())

        val legacyContent = objectMapper.writeValueAsString("## Step 1\n[00:00 - 00:01]\nHello")
        mockMvc.perform(
            post("/api/me/tutorials/$tutorialId/source/validate")
                .header("Authorization", bearer(author))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"content":$legacyContent}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.valid").value(true))
            .andExpect(jsonPath("$.data.errors").isEmpty())
    }

    @Test
    fun validateSourceShouldRejectMalformedMetadataTimestampAndRange() {
        val author = user("validate_meta_bad")
        val community = communityFactory.createCommunity("Authoring Metadata Bad", "authoring-metadata-bad", author.id!!)
        val tutorialId = createDraft(author, community.id!!)
        val malformed = objectMapper.writeValueAsString(
            """
            ---
            00:xx:00 - 00:00:20
            >- Intro brief <-
            ---
            ## Step 1
            """.trimIndent(),
        )

        mockMvc.perform(
            post("/api/me/tutorials/$tutorialId/source/validate")
                .header("Authorization", bearer(author))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"content":$malformed}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.valid").value(false))
            .andExpect(jsonPath("$.data.errors[0].code").value("STEP_TIME_FORMAT_INVALID"))
            .andExpect(jsonPath("$.data.errors[0].line").value(2))
            .andExpect(jsonPath("$.data.errors[0].stepIndex").value(0))
            .andExpect(jsonPath("$.data.errors[0].stepTitle").value("Step 1"))

        val badRange = objectMapper.writeValueAsString(
            """
            ---
            00:00:20 - 00:00:10
            >- bad range <-
            ---
            ## Step 1
            """.trimIndent(),
        )
        mockMvc.perform(
            post("/api/me/tutorials/$tutorialId/source/validate")
                .header("Authorization", bearer(author))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"content":$badRange}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.valid").value(false))
            .andExpect(jsonPath("$.data.errors[0].code").value("STEP_TIME_REVERSED"))
    }

    @Test
    fun validateSourceShouldRejectMetadataTimestampExceedsDurationAndEmitHints() {
        val author = user("validate_meta_duration")
        val community = communityFactory.createCommunity("Authoring Metadata Duration", "authoring-metadata-duration", author.id!!)
        val tutorialId = createDraft(author, community.id!!)
        val videoId = uploadSourceVideo(author, tutorialId)
        contentJdbc.update(
            "UPDATE videos SET status = 'READY', playback_url = ?, duration_ms = 1000 WHERE id = ?",
            "/file/public/videos/$videoId/hls/master.m3u8",
            videoId,
        )
        val content = objectMapper.writeValueAsString(
            """
            ---
            00:00:00.000 - 00:00:02.000
            ---
            ## Step 1
            """.trimIndent(),
        )

        mockMvc.perform(
            post("/api/me/tutorials/$tutorialId/source/validate")
                .header("Authorization", bearer(author))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"content":$content}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.valid").value(false))
            .andExpect(jsonPath("$.data.errors[0].code").value("STEP_TIME_EXCEEDS_VIDEO_DURATION"))
            .andExpect(jsonPath("$.data.hints[0].code").value("STEP_BRIEF_EMPTY"))
            .andExpect(jsonPath("$.data.hints[0].stepIndex").value(0))
            .andExpect(jsonPath("$.data.hints[0].stepTitle").value("Step 1"))
            .andExpect(jsonPath("$.data.hints[1].code").value("COVER_NOT_UPLOADED"))
            .andExpect(jsonPath("$.data.hints[2].code").value("SUBTITLE_NOT_UPLOADED"))
    }

    @Test
    fun previewWorkspaceShouldSignPrivateVttUrlsAndReturnAuthorProfile() {
        val author = user("preview_author")
        val avatarUrl = "/file/public/avatars/${author.id}/avatar.png"
        identityJdbc.update("UPDATE users SET avatar_url = ? WHERE id = ?", avatarUrl, author.id!!)
        val community = communityFactory.createCommunity("Authoring Preview", "authoring-preview", author.id!!)
        val tutorialId = createDraft(author, community.id!!)
        uploadTutorialSource(author, tutorialId)
        val videoId = uploadSourceVideo(author, tutorialId)
        contentJdbc.update(
            "UPDATE videos SET status = 'READY', playback_url = ?, poster_url = ?, duration_ms = 1000, media_completed_at = CURRENT_TIMESTAMP WHERE id = ?",
            "/file/public/videos/$videoId/hls/master.m3u8",
            "/file/public/videos/$videoId/poster/cover.jpg",
            videoId,
        )
        contentJdbc.update(
            "INSERT INTO video_tracks (video_id, language, label, kind, raw_url, vtt_url, status) VALUES (?, 'zh-CN', 'Chinese', 'SUBTITLE', ?, ?, 'READY')",
            videoId,
            "/file/private/videos/$videoId/raw/subtitles/zh-CN.vtt",
            "/file/private/videos/$videoId/raw/subtitles/zh-CN.vtt",
        )
        contentJdbc.update(
            "INSERT INTO video_tracks (video_id, language, label, kind, raw_url, vtt_url, status) VALUES (?, 'en', 'English', 'SUBTITLE', ?, ?, 'READY')",
            videoId,
            "/file/public/videos/$videoId/subtitles/en.vtt",
            "/file/public/videos/$videoId/subtitles/en.vtt",
        )

        mockMvc.perform(get("/api/me/tutorials/$tutorialId/preview-workspace").header("Authorization", bearer(author)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.author.id").value(author.id!!))
            .andExpect(jsonPath("$.data.author.nickname").value(author.nickname))
            .andExpect(jsonPath("$.data.author.avatar.url").value(avatarUrl))
            .andExpect(jsonPath("$.data.tutorial.stats.viewCount").value(0))
            .andExpect(jsonPath("$.data.video.status").value("READY"))
            .andExpect(jsonPath("$.data.video.tracks[1].kind").value("subtitles"))
            .andExpect(jsonPath("$.data.video.tracks[1].srclang").value("zh-CN"))
            .andExpect(jsonPath("$.data.video.tracks[1].url").value(org.hamcrest.Matchers.containsString("?expires=")))
            .andExpect(jsonPath("$.data.video.tracks[1].url").value(org.hamcrest.Matchers.containsString("&sign=")))
            .andExpect(jsonPath("$.data.source.url").value(org.hamcrest.Matchers.containsString("?expires=")))
            .andExpect(jsonPath("$.data.source.url").value(org.hamcrest.Matchers.containsString("&sign=")))
            .andExpect(jsonPath("$.data.source.content").doesNotExist())
            .andExpect(jsonPath("$.data.viewerState.liked").value(false))
            .andExpect(jsonPath("$.data.tracks").doesNotExist())
    }

    @Test
    fun previewWorkspaceShouldSignUploadedVttSubtitleReadyTrack() {
        val author = user("preview_vtt_author")
        val community = communityFactory.createCommunity("Authoring Preview VTT", "authoring-preview-vtt", author.id!!)
        val tutorialId = createDraft(author, community.id!!)
        uploadTutorialSource(author, tutorialId)
        val videoId = uploadSourceVideo(author, tutorialId)
        contentJdbc.update(
            "UPDATE videos SET status = 'READY', playback_url = ?, poster_url = ?, duration_ms = 1000, media_completed_at = CURRENT_TIMESTAMP WHERE id = ?",
            "/file/public/videos/$videoId/hls/master.m3u8",
            "/file/public/videos/$videoId/poster/cover.jpg",
            videoId,
        )
        val subtitle = createUploadSession(
            author,
            subtitlePayload(videoId, fileName = "zh-CN.vtt", contentType = "text/vtt", language = "zh-CN", format = "vtt"),
        )
        completeUpload(author, subtitle["uploadSessionId"].asText(), subtitle["uploadUrl"].asText(), StorageObjectHead(12, VALID_SHA256, "text/vtt"))

        mockMvc.perform(get("/api/me/tutorials/$tutorialId/preview-workspace").header("Authorization", bearer(author)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.video.tracks[0].srclang").value("zh-CN"))
            .andExpect(jsonPath("$.data.video.tracks[0].url").value(org.hamcrest.Matchers.containsString("?expires=")))
            .andExpect(jsonPath("$.data.video.tracks[0].url").value(org.hamcrest.Matchers.containsString("&sign=")))
            .andExpect(jsonPath("$.data.video.tracks[0].default").value(false))
            .andExpect(jsonPath("$.data.tracks").doesNotExist())
    }

    @Test
    fun previewWorkspaceShouldRequirePlaybackUrlWhenVideoReadyButAllowMissingDuration() {
        val author = user("preview_require_author")
        val community = communityFactory.createCommunity("Authoring Preview Require", "authoring-preview-require", author.id!!)
        val tutorialId = createDraft(author, community.id!!)
        uploadTutorialSource(author, tutorialId)
        val videoId = uploadSourceVideo(author, tutorialId)

        contentJdbc.update("UPDATE videos SET status = 'READY', playback_url = NULL, duration_ms = 1000 WHERE id = ?", videoId)
        mockMvc.perform(get("/api/me/tutorials/$tutorialId/preview-workspace").header("Authorization", bearer(author)))
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.RESOURCE_NOT_READY))

        contentJdbc.update("UPDATE videos SET status = 'READY', playback_url = ?, duration_ms = NULL WHERE id = ?", "/file/public/videos/$videoId/hls/master.m3u8", videoId)
        mockMvc.perform(get("/api/me/tutorials/$tutorialId/preview-workspace").header("Authorization", bearer(author)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.video.playbackUrl").value("/file/public/videos/$videoId/hls/master.m3u8"))
            .andExpect(jsonPath("$.data.video.durationMs").value(org.hamcrest.Matchers.nullValue()))

        contentJdbc.update("UPDATE videos SET status = 'READY', playback_url = ?, duration_ms = 1000 WHERE id = ?", "/file/public/videos/$videoId/hls/master.m3u8", videoId)
        mockMvc.perform(get("/api/me/tutorials/$tutorialId/preview-workspace").header("Authorization", bearer(author)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.video.playbackUrl").value("/file/public/videos/$videoId/hls/master.m3u8"))
            .andExpect(jsonPath("$.data.video.durationMs").value(1000))
    }

    @Test
    fun detailShouldFailWhenPrimaryVideoOrCommunityIsMissing() {
        val author = user("detail_guard_author")
        val community = communityFactory.createCommunity("Authoring Detail Guard", "authoring-detail-guard", author.id!!)
        val tutorialId = createDraft(author, community.id!!)
        val primaryVideoId = tutorialsMapper.findById(tutorialId)?.primaryVideoId!!

        contentJdbc.update("UPDATE tutorials SET primary_video_id = NULL WHERE id = ?", tutorialId)
        contentJdbc.update("UPDATE videos SET deleted_at = CURRENT_TIMESTAMP WHERE id = ?", primaryVideoId)
        mockMvc.perform(get("/api/me/tutorials/$tutorialId").header("Authorization", bearer(author)))
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.RESOURCE_NOT_READY))

        val secondId = createDraft(author, community.id!!)
        contentJdbc.update("UPDATE communities SET status = 'DELETED', deleted_at = CURRENT_TIMESTAMP WHERE id = ?", community.id!!)
        mockMvc.perform(get("/api/me/tutorials/$secondId").header("Authorization", bearer(author)))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.NOT_FOUND))
    }

    @Test
    fun completeUploadSessionShouldRecheckAuthoringLockAfterSubmitReview() {
        val author = user("complete_lock_author")
        val community = communityFactory.createCommunity("Authoring Complete Lock", "authoring-complete-lock", author.id!!)
        val tutorialId = createDraft(author, community.id!!)
        val lateSource = createUploadSession(author, tutorialSourcePayload(tutorialId, "replacement.md"))
        val lateVideo = createUploadSession(author, sourceVideoPayload(tutorialId, "replacement.mov"))

        uploadTutorialSource(author, tutorialId)
        val videoId = uploadSourceVideo(author, tutorialId)
        contentJdbc.update(
            "UPDATE videos SET status = 'READY', playback_url = ?, poster_url = ?, duration_ms = 1000, media_completed_at = CURRENT_TIMESTAMP WHERE id = ?",
            "/file/public/videos/$videoId/hls/master.m3u8",
            "/file/public/videos/$videoId/poster/cover.jpg",
            videoId,
        )
        val sourceBefore = tutorialsMapper.findById(tutorialId)?.sourceUrl
        val videoSourceBefore = videosMapper.findById(videoId)?.sourceUrl
        mockMvc.perform(post("/api/tutorials/$tutorialId/submit-review").header("Authorization", bearer(author)))
            .andExpect(status().isOk)

        completeUploadShouldFail(
            author,
            lateSource["uploadSessionId"].asText(),
            lateSource["uploadUrl"].asText(),
            StorageObjectHead(12, VALID_SHA256, "text/markdown"),
            ApiErrorCodes.STATUS_INVALID,
        )
        completeUploadShouldFail(
            author,
            lateVideo["uploadSessionId"].asText(),
            lateVideo["uploadUrl"].asText(),
            StorageObjectHead(123, VALID_SHA256, "video/mp4"),
            ApiErrorCodes.STATUS_INVALID,
        )

        assertThat(tutorialsMapper.findById(tutorialId)?.sourceUrl).isEqualTo(sourceBefore)
        assertThat(videosMapper.findById(videoId)?.sourceUrl).isEqualTo(videoSourceBefore)
    }

    @Test
    fun submitReviewShouldRequireReadyPrimaryVideoToMatchCreatorContract() {
        val author = user("ready_author")
        val community = communityFactory.createCommunity("Authoring Ready Video", "authoring-ready-video", author.id!!)
        val tutorialId = createDraft(author, community.id!!)
        putTutorialSource(
            author,
            tutorialId,
            """
            ---
            00:00:00.000 - 00:00:01.000
            ---
            ## Step 1
            Do it
            """.trimIndent(),
        )
        val videoId = uploadSourceVideo(author, tutorialId)
        contentJdbc.update(
            "UPDATE videos SET status = 'READY', playback_url = ?, duration_ms = 28433 WHERE id = ?",
            "/file/public/videos/$videoId/hls/master.m3u8",
            videoId,
        )

        mockMvc.perform(post("/api/tutorials/$tutorialId/submit-review").header("Authorization", bearer(author)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.reviewStatus").value("PENDING_REVIEW"))
    }

    @Test
    fun submitReviewShouldUseActualVideoDurationForTimestampBounds() {
        val author = user("duration_author")
        val community = communityFactory.createCommunity("Authoring Duration", "authoring-duration", author.id!!)
        val tutorialId = createDraft(author, community.id!!)
        putTutorialSource(
            author,
            tutorialId,
            """
            ---
            00:00:00.000 - 00:00:19.387
            ---
            ## Step 1
            Do it
            """.trimIndent(),
        )
        val videoId = uploadSourceVideo(author, tutorialId)
        contentJdbc.update(
            "UPDATE videos SET status = 'READY', playback_url = ?, poster_url = ?, duration_ms = 28433, width = 1920, height = 1080, media_completed_at = CURRENT_TIMESTAMP WHERE id = ?",
            "/file/public/videos/$videoId/hls/master.m3u8",
            "/file/public/videos/$videoId/poster/cover.jpg",
            videoId,
        )

        mockMvc.perform(post("/api/tutorials/$tutorialId/submit-review").header("Authorization", bearer(author)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.reviewStatus").value("PENDING_REVIEW"))
    }

    private fun publishReadyTutorial(author: User, admin: User, titlePrefix: String): PublishedTutorialIds {
        val unique = System.nanoTime().toString()
        val community = communityFactory.createCommunity("$titlePrefix $unique", "published-$unique", author.id!!)
        val tutorialId = createDraft(author, community.id!!)
        mockMvc.perform(
            patch("/api/tutorials/$tutorialId")
                .header("Authorization", bearer(author))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"title":"$titlePrefix $unique"}"""),
        )
            .andExpect(status().isOk)
        uploadTutorialSource(author, tutorialId)
        val videoId = uploadSourceVideo(author, tutorialId)
        contentJdbc.update(
            "UPDATE videos SET status = 'READY', playback_url = ?, poster_url = ?, duration_ms = 28433, width = 1920, height = 1080, media_completed_at = CURRENT_TIMESTAMP WHERE id = ?",
            "/file/public/videos/$videoId/hls/master.m3u8",
            "/file/public/videos/$videoId/poster/cover.jpg",
            videoId,
        )
        mockMvc.perform(post("/api/tutorials/$tutorialId/submit-review").header("Authorization", bearer(author)))
            .andExpect(status().isOk)
        mockMvc.perform(post("/api/tutorials/$tutorialId/review/approve").header("Authorization", bearer(admin)))
            .andExpect(status().isOk)
        assertThat(tutorialsMapper.findById(tutorialId)?.status).isEqualTo("PUBLISHED")
        assertThat(tutorialsMapper.findById(tutorialId)?.reviewStatus).isEqualTo("APPROVED")
        return PublishedTutorialIds(tutorialId, videoId)
    }

    private data class PublishedTutorialIds(val tutorialId: Long, val videoId: Long)

    private fun createDraft(author: User, communityId: Long): Long {
        val json = mockMvc.perform(
            post("/api/tutorials")
                .header("Authorization", bearer(author))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"communityId":$communityId,"title":"Draft","summary":"Draft summary"}"""),
        )
            .andExpect(status().isOk)
            .andReturn()
            .response
            .contentAsString
        return objectMapper.readTree(json)["data"]["id"].asLong()
    }

    private fun uploadTutorialSource(author: User, tutorialId: Long) {
        putTutorialSource(author, tutorialId, "## Step 1\n[00:00 - 00:01]\nDo it")
    }

    private fun putTutorialSource(author: User, tutorialId: Long, content: String) {
        val escaped = objectMapper.writeValueAsString(content)
        mockMvc.perform(
            put("/api/me/tutorials/$tutorialId/source")
                .header("Authorization", bearer(author))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"content":$escaped}"""),
        )
            .andExpect(status().isOk)
    }

    private fun uploadSourceVideo(author: User, tutorialId: Long): Long {
        val create = createUploadSession(author, sourceVideoPayload(tutorialId, "source.mp4"))
        completeUpload(author, create["uploadSessionId"].asText(), create["uploadUrl"].asText(), StorageObjectHead(123, VALID_SHA256, "video/mp4"))
        return create["ownerId"].asLong()
    }

    private fun createUploadSession(author: User, payload: String) =
        objectMapper.readTree(
            mockMvc.perform(
                post("/api/resources/upload-sessions")
                    .header("Authorization", bearer(author))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(payload),
            )
                .andExpect(status().isOk)
                .andReturn()
                .response
                .contentAsString,
        )["data"]

    private fun createUploadSessionShouldFail(author: User, payload: String, code: Int) {
        mockMvc.perform(
            post("/api/resources/upload-sessions")
                .header("Authorization", bearer(author))
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload),
        )
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value(code))
    }

    private fun completeUpload(author: User, sessionId: String, url: String, head: StorageObjectHead) {
        `when`(storageHeadClient.head(url)).thenReturn(head)
        if (url.endsWith(".vtt")) {
            `when`(storageObjectClient.readText(url, 1024 * 1024L)).thenReturn("WEBVTT\n\n00:00.000 --> 00:01.000\n字幕")
        }
        mockMvc.perform(
            post("/api/resources/upload-sessions/$sessionId/complete")
                .header("Authorization", bearer(author)),
        )
            .andExpect(status().isOk)
    }

    private fun completeUploadShouldFail(author: User, sessionId: String, url: String, head: StorageObjectHead, code: Int) {
        `when`(storageHeadClient.head(url)).thenReturn(head)
        mockMvc.perform(
            post("/api/resources/upload-sessions/$sessionId/complete")
                .header("Authorization", bearer(author)),
        )
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value(code))
    }

    private fun tutorialSourcePayload(tutorialId: Long, fileName: String): String =
        """
        {
          "resourceType":"TUTORIAL_SOURCE",
          "ownerType":"TUTORIAL",
          "ownerId":$tutorialId,
          "purpose":"upload_tutorial_source",
          "fileName":"$fileName",
          "contentType":"text/markdown",
          "sizeBytes":12,
          "sha256":"$VALID_SHA256"
        }
        """.trimIndent()

    private fun coverPayload(tutorialId: Long): String =
        """
        {
          "resourceType":"IMAGE",
          "ownerType":"TUTORIAL",
          "ownerId":$tutorialId,
          "purpose":"upload_cover",
          "fileName":"cover.png",
          "contentType":"image/png",
          "sizeBytes":12,
          "sha256":"$VALID_SHA256"
        }
        """.trimIndent()

    private fun sourceVideoPayload(tutorialId: Long, fileName: String): String =
        """
        {
          "resourceType":"VIDEO",
          "ownerType":"TUTORIAL",
          "ownerId":$tutorialId,
          "purpose":"upload_source_video",
          "fileName":"$fileName",
          "contentType":"video/mp4",
          "sizeBytes":123,
          "sha256":"$VALID_SHA256"
        }
        """.trimIndent()

    private fun subtitlePayload(
        videoId: Long,
        fileName: String = "zh.vtt",
        contentType: String = "text/vtt",
        language: String = "zh",
        format: String = "vtt",
    ): String =
        """
        {
          "resourceType":"SUBTITLE",
          "ownerType":"VIDEO",
          "ownerId":$videoId,
          "purpose":"upload_subtitle",
          "fileName":"$fileName",
          "contentType":"$contentType",
          "sizeBytes":12,
          "sha256":"$VALID_SHA256",
          "metadata":{"language":"$language","format":"$format","label":"Chinese"}
        }
        """.trimIndent()

    private fun user(prefix: String): User {
        val unique = System.nanoTime().toString()
        return authFactory.createUserWithPassword("${prefix}_$unique", prefix, "$prefix$unique@test.com", "123456")
    }

    private fun bearer(user: User): String = tokenHelper.bearer(tokenHelper.createAccessToken(user, 3600))

    private fun storageObjectCount(bucket: String, key: String): Int =
        if (objectMetaDataMapper.findByBucketAndKey(bucket, key) == null) 0 else 1

    private fun anyCredentialRequest(): IssueResourceCredentialRequest =
        any(IssueResourceCredentialRequest::class.java)
            ?: IssueResourceCredentialRequest("oss:PutObject", "private", "dummy", "1", "upload_source_video")

    private fun anySubmitCommand(): SubmitMediaPipelineCommand =
        any(SubmitMediaPipelineCommand::class.java)
            ?: SubmitMediaPipelineCommand(
                pipelineId = "dummy",
                videoId = 0,
                sourceObject = MediaObjectRef("private", "dummy"),
                outputObject = MediaOutputRef("public", "videos/0/"),
                stages = emptyList(),
            )

    private companion object {
        const val VALID_SHA256 = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"
    }
}
