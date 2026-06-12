package com.meow.bootstrap

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.meow.auth.fixture.AuthTestDataFactory
import com.meow.common.exception.ApiErrorCodes
import com.meow.common.util.TestSql
import com.meow.community.fixture.CommunityTestDataFactory
import com.meow.credential.dto.IssueResourceCredentialRequest
import com.meow.credential.dto.SignedCredentialResponse
import com.meow.credential.service.CredentialService
import com.meow.media.client.MediaClient
import com.meow.media.client.dto.MediaObjectRef
import com.meow.media.client.dto.MediaOutputRef
import com.meow.media.client.dto.MediaPipelineStatusResult
import com.meow.media.client.dto.SubmitMediaPipelineCommand
import com.meow.media.client.dto.SubmitMediaPipelineResult
import com.meow.media.pipeline.MediaPipelineStatus
import com.meow.resource.dto.StorageObjectHead
import com.meow.resource.service.StorageHeadClient
import org.assertj.core.api.Assertions.assertThat
import org.hamcrest.Matchers.containsString
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.`when`
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.mock.mockito.MockBean
import org.springframework.http.MediaType
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.TestPropertySource
import org.springframework.test.context.jdbc.Sql
import org.springframework.test.context.jdbc.Sql.ExecutionPhase
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.util.UUID

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = ["meow.media.enabled=true"])
@Sql(
    scripts = [
        TestSql.IDENTITY_SCHEMA,
        TestSql.CONTENT_SCHEMA,
        TestSql.RECORD_SCHEMA,
        TestSql.STORAGE_SCHEMA,
        TestSql.IDENTITY_CLEANUP,
        TestSql.CONTENT_CLEANUP,
        TestSql.RECORD_CLEANUP,
        TestSql.STORAGE_CLEANUP,
    ],
    executionPhase = ExecutionPhase.BEFORE_TEST_METHOD,
)
@Sql(
    scripts = [TestSql.IDENTITY_CLEANUP, TestSql.CONTENT_CLEANUP, TestSql.RECORD_CLEANUP, TestSql.STORAGE_CLEANUP],
    executionPhase = ExecutionPhase.AFTER_TEST_METHOD,
)
class AdminBootstrapIntegrationTest {
    @Autowired private lateinit var mockMvc: MockMvc
    @Autowired private lateinit var objectMapper: ObjectMapper
    @Autowired private lateinit var properties: AdminBootstrapProperties
    @Autowired private lateinit var service: AdminBootstrapService
    @Autowired private lateinit var authFactory: AuthTestDataFactory
    @Autowired private lateinit var communityFactory: CommunityTestDataFactory

    @MockBean private lateinit var storageHeadClient: StorageHeadClient
    @MockBean private lateinit var credentialService: CredentialService
    @MockBean private lateinit var mediaClient: MediaClient

    @BeforeEach
    fun setup() {
        properties.enabled = true
        properties.username = "boot_admin"
        properties.email = "boot_admin@example.com"
        properties.nickname = "Boot Admin"
        properties.password = "123456"
        `when`(credentialService.issueResourceCredential(anyCredentialRequest()))
            .thenReturn(SignedCredentialResponse("write-token", java.time.Instant.now().plusSeconds(900).epochSecond, "test-key"))
        `when`(mediaClient.submitPipeline(anySubmitCommand())).thenAnswer { invocation ->
            val command = invocation.getArgument<SubmitMediaPipelineCommand>(0)
            SubmitMediaPipelineResult(command.pipelineId, MediaPipelineStatus.QUEUED, true)
        }
        `when`(mediaClient.getPipelineStatus(anyString())).thenAnswer { invocation ->
            MediaPipelineStatusResult(
                pipelineId = invocation.getArgument(0),
                status = MediaPipelineStatus.SUCCEEDED,
                durationMs = 28433,
                width = 1920,
                height = 1080,
            )
        }
    }

    @AfterEach
    fun cleanup() {
        properties.enabled = false
        properties.password = ""
    }

    @Test
    fun adminCanLogin() {
        service.ensureAdminUser()

        val response = login(properties.email, properties.password)

        assertThat(response["accessToken"].asText()).isNotBlank()
        assertThat(response["user"]["role"].asText()).isEqualTo("ADMIN")
    }

    @Test
    fun adminCanExecuteAdminFunction() {
        service.ensureAdminUser()
        val adminToken = login(properties.username, properties.password)["accessToken"].asText()
        assertAdminCanApproveTutorial(adminToken)
    }

    @Test
    fun adminPasswordResetCanStillExecuteAdminFunction() {
        properties.password = "oldpass"
        service.ensureAdminUser()
        assertThat(login(properties.username, "oldpass")["user"]["role"].asText()).isEqualTo("ADMIN")

        properties.password = "newpass"
        val result = service.ensureAdminUser()

        assertThat(result).isEqualTo(AdminBootstrapResult.PasswordReset(properties.username))
        loginShouldFail(properties.username, "oldpass")
        val adminToken = login(properties.username, "newpass")["accessToken"].asText()
        assertThat(login(properties.email, "newpass")["user"]["role"].asText()).isEqualTo("ADMIN")
        assertAdminCanApproveTutorial(adminToken)
    }

    private fun assertAdminCanApproveTutorial(adminToken: String) {
        val author = authFactory.createUserWithPassword("boot_author", "Boot Author", "boot_author@example.com", "123456")
        val authorToken = login(author.username, "123456")["accessToken"].asText()
        val suffix = UUID.randomUUID().toString().take(8)
        val community = communityFactory.createCommunity("Bootstrap Review $suffix", "bootstrap-review-$suffix", author.id!!)
        val tutorialId = createDraft(authorToken, community.id!!)

        uploadTutorialSource(authorToken, tutorialId)
        val videoId = uploadSourceVideo(authorToken, tutorialId)
        val pipelineId = transcodeVideo(authorToken, tutorialId, videoId)
        syncPipeline(adminToken, pipelineId, videoId)
        mockMvc.perform(post("/api/tutorials/$tutorialId/submit-review").header("Authorization", bearer(authorToken)))
            .andExpect(status().isOk)

        mockMvc.perform(post("/api/tutorials/$tutorialId/review/approve").header("Authorization", bearer(authorToken)))
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.FORBIDDEN))

        mockMvc.perform(post("/api/tutorials/$tutorialId/review/approve").header("Authorization", bearer(adminToken)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.videoStatus").value("READY"))
    }

    private fun login(account: String, password: String): JsonNode =
        objectMapper.readTree(
            mockMvc.perform(
                post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""{"account":"$account","password":"$password"}"""),
            )
                .andExpect(status().isOk)
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty)
                .andReturn()
                .response
                .contentAsString,
        )["data"]

    private fun loginShouldFail(account: String, password: String) {
        mockMvc.perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"account":"$account","password":"$password"}"""),
        )
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.message").value(containsString("账号或密码错误")))
    }

    private fun createDraft(token: String, communityId: Long): Long =
        objectMapper.readTree(
            mockMvc.perform(
                post("/api/tutorials")
                    .header("Authorization", bearer(token))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""{"communityId":$communityId,"title":"Draft","summary":"Draft summary"}"""),
            )
                .andExpect(status().isOk)
                .andReturn()
                .response
                .contentAsString,
        )["data"]["id"].asLong()

    private fun uploadTutorialSource(token: String, tutorialId: Long) {
        mockMvc.perform(
            put("/api/me/tutorials/$tutorialId/source")
                .header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"content":"## Step 1\n[00:00 - 00:01]\nDo it"}"""),
        )
            .andExpect(status().isOk)
    }

    private fun uploadSourceVideo(token: String, tutorialId: Long): Long {
        val create = createUploadSession(token, sourceVideoPayload(tutorialId))
        completeUpload(token, create["uploadSessionId"].asText(), create["uploadUrl"].asText(), StorageObjectHead(123, VALID_SHA256, "video/mp4"))
        return create["ownerId"].asLong()
    }

    private fun transcodeVideo(token: String, tutorialId: Long, videoId: Long): String {
        val response = mockMvc.perform(post("/api/me/tutorials/$tutorialId/videos/$videoId/transcode").header("Authorization", bearer(token)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.status").value("PROCESSING"))
            .andReturn()
            .response
            .contentAsString
        return objectMapper.readTree(response)["data"]["pipelineId"].asText()
    }

    private fun syncPipeline(adminToken: String, pipelineId: String, videoId: Long) {
        mockMediaOutputs(videoId)
        mockMvc.perform(post("/api/media/pipelines/$pipelineId/sync").header("Authorization", bearer(adminToken)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.status").value("SUCCEEDED"))
            .andExpect(jsonPath("$.data.videoStatus").value("READY"))
    }

    private fun mockMediaOutputs(videoId: Long) {
        `when`(storageHeadClient.head("/file/public/videos/$videoId/hls/master.m3u8"))
            .thenReturn(StorageObjectHead(123, null, "application/vnd.apple.mpegurl"))
        `when`(storageHeadClient.head("/file/public/videos/$videoId/poster/cover.jpg"))
            .thenReturn(StorageObjectHead(123, null, "image/jpeg"))
    }

    private fun createUploadSession(token: String, payload: String): JsonNode =
        objectMapper.readTree(
            mockMvc.perform(
                post("/api/resources/upload-sessions")
                    .header("Authorization", bearer(token))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(payload),
            )
                .andExpect(status().isOk)
                .andReturn()
                .response
                .contentAsString,
        )["data"]

    private fun completeUpload(token: String, sessionId: String, url: String, head: StorageObjectHead) {
        `when`(storageHeadClient.head(url)).thenReturn(head)
        mockMvc.perform(
            post("/api/resources/upload-sessions/$sessionId/complete")
                .header("Authorization", bearer(token)),
        ).andExpect(status().isOk)
    }

    private fun tutorialSourcePayload(tutorialId: Long): String =
        """
        {
          "resourceType":"TUTORIAL_SOURCE",
          "ownerType":"TUTORIAL",
          "ownerId":$tutorialId,
          "purpose":"upload_tutorial_source",
          "fileName":"tutorial.md",
          "contentType":"text/markdown",
          "sizeBytes":12,
          "sha256":"$VALID_SHA256"
        }
        """.trimIndent()

    private fun sourceVideoPayload(tutorialId: Long): String =
        """
        {
          "resourceType":"VIDEO",
          "ownerType":"TUTORIAL",
          "ownerId":$tutorialId,
          "purpose":"upload_source_video",
          "fileName":"source.mp4",
          "contentType":"video/mp4",
          "sizeBytes":123,
          "sha256":"$VALID_SHA256"
        }
        """.trimIndent()

    private fun bearer(token: String): String = "Bearer $token"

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

    private fun anyString(): String = any(String::class.java) ?: "dummy"

    private companion object {
        const val VALID_SHA256 = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"
    }
}
