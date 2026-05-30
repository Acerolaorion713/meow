package com.meow.media.e2e

import com.fasterxml.jackson.databind.ObjectMapper
import com.meow.auth.fixture.AuthTestDataFactory
import com.meow.common.exception.ApiErrorCodes
import com.meow.common.support.TestTokenHelper
import com.meow.common.util.TestSql
import com.meow.community.fixture.CommunityTestDataFactory
import com.meow.content.entity.Tutorials
import com.meow.credential.dto.IssueResourceCredentialRequest
import com.meow.credential.dto.SignedCredentialResponse
import com.meow.credential.service.CredentialService
import com.meow.gateway.internal.mapper.content.TutorialsMapper
import com.meow.media.client.MediaClient
import com.meow.media.client.dto.MediaObjectRef
import com.meow.media.client.dto.MediaOutputRef
import com.meow.media.client.dto.MediaPipelineStatusResult
import com.meow.media.client.dto.SubmitMediaPipelineCommand
import com.meow.media.client.dto.SubmitMediaPipelineResult
import com.meow.media.client.exception.MediaClientException
import com.meow.media.pipeline.MediaPipelineStatus
import com.meow.resource.dto.StorageObjectHead
import com.meow.resource.service.StorageHeadClient
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.anyString
import org.mockito.Mockito.`when`
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.mock.mockito.MockBean
import org.springframework.http.MediaType
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.jdbc.Sql
import org.springframework.test.context.jdbc.Sql.ExecutionPhase
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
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
class MediaUploadToWorkspaceApiE2ETest {
    @Autowired private lateinit var mockMvc: MockMvc
    @Autowired private lateinit var objectMapper: ObjectMapper
    @Autowired private lateinit var tokenHelper: TestTokenHelper
    @Autowired private lateinit var authTestDataFactory: AuthTestDataFactory
    @Autowired private lateinit var communityTestDataFactory: CommunityTestDataFactory
    @Autowired private lateinit var tutorialsMapper: TutorialsMapper

    @MockBean private lateinit var storageHeadClient: StorageHeadClient
    @MockBean private lateinit var credentialService: CredentialService
    @MockBean private lateinit var mediaClient: MediaClient

    @BeforeEach
    fun setupMocks() {
        `when`(credentialService.issueResourceCredential(anyCredentialRequest()))
            .thenReturn(SignedCredentialResponse("write-token", java.time.Instant.now().plusSeconds(900).epochSecond, "test-key"))
        `when`(mediaClient.submitPipeline(anySubmitCommand())).thenAnswer { invocation ->
            val command = invocation.getArgument<SubmitMediaPipelineCommand>(0)
            SubmitMediaPipelineResult(command.pipelineId, MediaPipelineStatus.QUEUED, true)
        }
        `when`(mediaClient.getPipelineStatus(anyString())).thenAnswer { invocation ->
            MediaPipelineStatusResult(invocation.getArgument(0), MediaPipelineStatus.SUCCEEDED)
        }
    }

    @Test
    fun httpUploadCompleteApproveSyncShouldExposePlayableWorkspace() {
        val ids = seedTutorial()
        val authorToken = bearer(ids.author)
        val adminToken = bearer(ids.admin.apply { role = "ADMIN" })
        uploadTutorialSource(ids, authorToken)

        val createJson = mockMvc.perform(
            post("/api/resources/upload-sessions")
                .header("Authorization", authorToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "resourceType": "VIDEO",
                      "ownerType": "TUTORIAL",
                      "ownerId": ${ids.tutorialId},
                      "purpose": "upload_source_video",
                      "fileName": "source.mp4",
                      "contentType": "video/mp4",
                      "sizeBytes": 123,
                      "sha256": "$VALID_SHA256"
                    }
                    """.trimIndent(),
                ),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.uploadSessionId").isNotEmpty)
            .andExpect(jsonPath("$.data.writeToken").value("write-token"))
            .andReturn()
            .response
            .contentAsString

        val create = objectMapper.readTree(createJson)["data"]
        val uploadSessionId = create["uploadSessionId"].asText()
        val uploadUrl = create["uploadUrl"].asText()
        val videoId = create["ownerId"].asLong()
        `when`(storageHeadClient.head(uploadUrl)).thenReturn(StorageObjectHead(123, VALID_SHA256, "video/mp4"))

        mockMvc.perform(
            post("/api/resources/upload-sessions/$uploadSessionId/complete")
                .header("Authorization", authorToken),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.status").value("COMPLETED"))

        submitReview(ids, authorToken)

        val approveJson = mockMvc.perform(
            post("/api/tutorials/${ids.tutorialId}/review/approve")
                .header("Authorization", adminToken),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.pipelineId").isNotEmpty)
            .andExpect(jsonPath("$.data.videoId").value(videoId))
            .andReturn()
            .response
            .contentAsString
        val pipelineId = objectMapper.readTree(approveJson)["data"]["pipelineId"].asText()

        mockMvc.perform(
            post("/api/media/pipelines/$pipelineId/sync")
                .header("Authorization", adminToken),
        )
            .andExpect(status().isOk)

        val workspaceJson = mockMvc.perform(get("/api/tutorials/${ids.tutorialId}/workspace"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.video.status").value("READY"))
            .andExpect(jsonPath("$.data.video.playbackUrl").value("/file/public/videos/$videoId/hls/master.m3u8"))
            .andExpect(jsonPath("$.data.video.posterUrl").value("/file/public/videos/$videoId/poster/cover.jpg"))
            .andReturn()
            .response
            .contentAsString
        assertThat(workspaceJson).doesNotContain("sourceUrl").doesNotContain("rawUrl")
    }

    @Test
    fun httpMediaAdminEndpointsAndUploadOwnershipShouldRejectUnauthorizedUsers() {
        val ids = seedTutorial()
        val authorToken = bearer(ids.author)
        val otherToken = bearer(ids.other)

        mockMvc.perform(
            post("/api/resources/upload-sessions")
                .header("Authorization", otherToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "resourceType": "VIDEO",
                      "ownerType": "TUTORIAL",
                      "ownerId": ${ids.tutorialId},
                      "purpose": "upload_source_video",
                      "fileName": "source.mp4",
                      "sha256": "$VALID_SHA256"
                    }
                    """.trimIndent(),
                ),
        )
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.FORBIDDEN))

        mockMvc.perform(
            post("/api/tutorials/${ids.tutorialId}/review/approve")
                .header("Authorization", authorToken),
        )
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.FORBIDDEN))

        mockMvc.perform(
            post("/api/media/pipelines/test-pipeline/sync")
                .header("Authorization", authorToken),
        )
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.FORBIDDEN))
    }

    @Test
    fun publicWorkspaceShouldRejectInvalidAuthorizationInsteadOfFallingBackToAnonymous() {
        val ids = seedTutorial()

        mockMvc.perform(
            get("/api/tutorials/${ids.tutorialId}/workspace")
                .header("Authorization", "Bearer invalid-token"),
        )
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.ACCESS_TOKEN_INVALID))
    }

    @Test
    fun mediaClientFailuresShouldReturnConflictCodeInsteadOfServerError() {
        val ids = seedTutorial()
        val authorToken = bearer(ids.author)
        val adminToken = bearer(ids.admin.apply { role = "ADMIN" })
        uploadTutorialSource(ids, authorToken)
        uploadSourceVideo(ids, authorToken)
        submitReview(ids, authorToken)
        `when`(mediaClient.submitPipeline(anySubmitCommand())).thenThrow(MediaClientException("media unavailable"))

        mockMvc.perform(
            post("/api/tutorials/${ids.tutorialId}/review/approve")
                .header("Authorization", adminToken),
        )
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.RESOURCE_PROCESSING))
    }

    @Test
    fun mediaSyncAndCancelClientFailuresShouldReturnConflictCodeInsteadOfServerError() {
        val ids = seedTutorial()
        val authorToken = bearer(ids.author)
        val adminToken = bearer(ids.admin.apply { role = "ADMIN" })
        uploadTutorialSource(ids, authorToken)
        uploadSourceVideo(ids, authorToken)
        submitReview(ids, authorToken)

        val approveJson = mockMvc.perform(
            post("/api/tutorials/${ids.tutorialId}/review/approve")
                .header("Authorization", adminToken),
        )
            .andExpect(status().isOk)
            .andReturn()
            .response
            .contentAsString
        val pipelineId = objectMapper.readTree(approveJson)["data"]["pipelineId"].asText()

        `when`(mediaClient.getPipelineStatus(pipelineId)).thenThrow(MediaClientException("media unavailable"))
        mockMvc.perform(
            post("/api/media/pipelines/$pipelineId/sync")
                .header("Authorization", adminToken),
        )
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.RESOURCE_PROCESSING))

        `when`(mediaClient.cancelPipeline(pipelineId)).thenThrow(MediaClientException("media unavailable"))
        mockMvc.perform(
            post("/api/media/pipelines/$pipelineId/cancel")
                .header("Authorization", adminToken),
        )
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.RESOURCE_PROCESSING))
    }

    @Test
    fun uploadSessionRequestValidationShouldRejectInvalidPayloads() {
        val ids = seedTutorial()
        val authorToken = bearer(ids.author)
        val invalidPayloads = listOf(
            """
            {"resourceType":"VIDEO","ownerType":"TUTORIAL","ownerId":0,"purpose":"upload_source_video","fileName":"source.mp4"}
            """.trimIndent(),
            """
            {"resourceType":"VIDEO","ownerType":"TUTORIAL","ownerId":${ids.tutorialId},"purpose":"upload_source_video","fileName":" "}
            """.trimIndent(),
            """
            {"resourceType":"VIDEO","ownerType":"TUTORIAL","ownerId":${ids.tutorialId},"purpose":"upload_source_video","fileName":"source.mp4","sizeBytes":-1}
            """.trimIndent(),
            """
            {"resourceType":"VIDEO","ownerType":"TUTORIAL","ownerId":${ids.tutorialId},"purpose":"upload_source_video","fileName":"source.mp4","sha256":"bad-sha"}
            """.trimIndent(),
            """
            {"resourceType":"VIDEO","ownerType":"TUTORIAL","ownerId":${ids.tutorialId},"purpose":" ","fileName":"source.mp4"}
            """.trimIndent(),
        )

        invalidPayloads.forEach { payload ->
            mockMvc.perform(
                post("/api/resources/upload-sessions")
                    .header("Authorization", authorToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(payload),
            )
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.code").value(ApiErrorCodes.PARAM_INVALID))
        }

        val videoId = uploadSourceVideo(ids, authorToken)
        mockMvc.perform(
            post("/api/resources/upload-sessions")
                .header("Authorization", authorToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "resourceType": "SUBTITLE",
                      "ownerType": "VIDEO",
                      "ownerId": $videoId,
                      "purpose": "upload_subtitle",
                      "fileName": "zh.srt",
                      "sha256": "$VALID_SHA256"
                    }
                    """.trimIndent(),
                ),
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.PARAM_INVALID))
    }

    private fun seedTutorial(): SeedIds {
        val unique = System.nanoTime().toString()
        val author = authTestDataFactory.createUserWithPassword("api_author_$unique", "Author", "api_author_$unique@test.com", "123456")
        val admin = authTestDataFactory.createUserWithPassword("api_admin_$unique", "Admin", "api_admin_$unique@test.com", "123456")
        val other = authTestDataFactory.createUserWithPassword("api_other_$unique", "Other", "api_other_$unique@test.com", "123456")
        val community = communityTestDataFactory.createCommunity("Media API $unique", "media-api-$unique", author.id!!)
        val tutorial = Tutorials(communityId = community.id!!, authorUserId = author.id!!, title = "Media API Tutorial")
        tutorialsMapper.insert(tutorial)
        return SeedIds(author, admin, other, tutorial.id!!)
    }

    private fun bearer(user: com.meow.auth.entity.User): String =
        tokenHelper.bearer(tokenHelper.createAccessToken(user, 3600))

    private fun uploadSourceVideo(ids: SeedIds, authorToken: String): Long {
        val createJson = mockMvc.perform(
            post("/api/resources/upload-sessions")
                .header("Authorization", authorToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "resourceType": "VIDEO",
                      "ownerType": "TUTORIAL",
                      "ownerId": ${ids.tutorialId},
                      "purpose": "upload_source_video",
                      "fileName": "source.mp4",
                      "contentType": "video/mp4",
                      "sizeBytes": 123,
                      "sha256": "$VALID_SHA256"
                    }
                    """.trimIndent(),
                ),
        )
            .andExpect(status().isOk)
            .andReturn()
            .response
            .contentAsString
        val create = objectMapper.readTree(createJson)["data"]
        val uploadSessionId = create["uploadSessionId"].asText()
        val uploadUrl = create["uploadUrl"].asText()
        val videoId = create["ownerId"].asLong()
        `when`(storageHeadClient.head(uploadUrl)).thenReturn(StorageObjectHead(123, VALID_SHA256, "video/mp4"))
        mockMvc.perform(
            post("/api/resources/upload-sessions/$uploadSessionId/complete")
                .header("Authorization", authorToken),
        )
            .andExpect(status().isOk)
        return videoId
    }

    private fun uploadTutorialSource(ids: SeedIds, authorToken: String) {
        val createJson = mockMvc.perform(
            post("/api/resources/upload-sessions")
                .header("Authorization", authorToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "resourceType": "TUTORIAL_SOURCE",
                      "ownerType": "TUTORIAL",
                      "ownerId": ${ids.tutorialId},
                      "purpose": "upload_tutorial_source",
                      "fileName": "tutorial.md",
                      "contentType": "text/markdown",
                      "sizeBytes": 12,
                      "sha256": "$VALID_SHA256"
                    }
                    """.trimIndent(),
                ),
        )
            .andExpect(status().isOk)
            .andReturn()
            .response
            .contentAsString
        val create = objectMapper.readTree(createJson)["data"]
        val uploadSessionId = create["uploadSessionId"].asText()
        val uploadUrl = create["uploadUrl"].asText()
        `when`(storageHeadClient.head(uploadUrl)).thenReturn(StorageObjectHead(12, VALID_SHA256, "text/markdown"))
        mockMvc.perform(
            post("/api/resources/upload-sessions/$uploadSessionId/complete")
                .header("Authorization", authorToken),
        )
            .andExpect(status().isOk)
    }

    private fun submitReview(ids: SeedIds, authorToken: String) {
        mockMvc.perform(
            post("/api/tutorials/${ids.tutorialId}/submit-review")
                .header("Authorization", authorToken),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.reviewStatus").value("PENDING_REVIEW"))
    }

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

    private data class SeedIds(
        val author: com.meow.auth.entity.User,
        val admin: com.meow.auth.entity.User,
        val other: com.meow.auth.entity.User,
        val tutorialId: Long,
    )

    private companion object {
        const val VALID_SHA256 = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"
    }
}
