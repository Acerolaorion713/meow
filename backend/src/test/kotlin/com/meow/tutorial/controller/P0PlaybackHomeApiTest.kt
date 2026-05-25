package com.meow.tutorial.controller

import com.fasterxml.jackson.databind.ObjectMapper
import com.meow.auth.fixture.AuthTestDataFactory
import com.meow.common.support.TestTokenHelper
import com.meow.common.util.TestSql
import com.meow.community.fixture.CommunityTestDataFactory
import com.meow.content.entity.Tutorials
import com.meow.content.entity.Videos
import com.meow.credential.dto.IssueResourceCredentialRequest
import com.meow.credential.dto.SignedCredentialResponse
import com.meow.credential.service.CredentialService
import com.meow.gateway.internal.mapper.content.TutorialsMapper
import com.meow.gateway.internal.mapper.content.VideosMapper
import com.meow.oss.service.StorageService
import com.meow.resource.dto.StorageObjectHead
import com.meow.resource.service.StorageHeadClient
import java.io.ByteArrayInputStream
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
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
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
class P0PlaybackHomeApiTest {
    @Autowired private lateinit var mockMvc: MockMvc
    @Autowired private lateinit var objectMapper: ObjectMapper
    @Autowired private lateinit var tokenHelper: TestTokenHelper
    @Autowired private lateinit var authFactory: AuthTestDataFactory
    @Autowired private lateinit var communityFactory: CommunityTestDataFactory
    @Autowired private lateinit var tutorialsMapper: TutorialsMapper
    @Autowired private lateinit var videosMapper: VideosMapper
    @Autowired private lateinit var storageService: StorageService
    @Autowired @Qualifier("contentJdbcTemplate") private lateinit var contentJdbc: JdbcTemplate

    @MockBean private lateinit var credentialService: CredentialService
    @MockBean private lateinit var storageHeadClient: StorageHeadClient

    @BeforeEach
    fun setup() {
        `when`(credentialService.issueResourceCredential(anyCredentialRequest()))
            .thenReturn(SignedCredentialResponse("write-token", java.time.Instant.now().plusSeconds(900).epochSecond, "test-key"))
    }

    @Test
    fun resourceTutorialSourceCompletesAndWorkspaceSourceIsFetchable() {
        val seed = seedPublishedReadyTutorial()
        val token = bearer(seed.author)
        val createJson = mockMvc.perform(
            post("/api/resources/upload-sessions")
                .header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"resourceType":"TUTORIAL_SOURCE","ownerType":"TUTORIAL","ownerId":${seed.tutorialId},"purpose":"upload_tutorial_source","fileName":"tutorial.md","contentType":"text/markdown","sha256":"$SHA"}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.url").value("/file/public/tutorials/${seed.tutorialId}/source/tutorial.md"))
            .andReturn().response.contentAsString
        val data = objectMapper.readTree(createJson)["data"]
        val uploadUrl = data["url"].asText()
        storageService.putObject("public", "tutorials/${seed.tutorialId}/source/tutorial.md", ByteArrayInputStream("# hello".toByteArray()), "text/markdown", 7)
        `when`(storageHeadClient.head(uploadUrl)).thenReturn(StorageObjectHead(7, SHA, "text/markdown"))

        mockMvc.perform(post("/api/resources/upload-sessions/${data["uploadSessionId"].asText()}/complete").header("Authorization", token))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.status").value("COMPLETED"))

        mockMvc.perform(get("/api/tutorials/${seed.tutorialId}/workspace"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.source.url").value(uploadUrl))

        val sourceResult = mockMvc.perform(get(uploadUrl))
            .andExpect(status().isOk)
            .andReturn()
        mockMvc.perform(asyncDispatch(sourceResult))
            .andExpect(status().isOk)
            .andExpect(content().string("# hello"))
    }

    @Test
    fun progressContinueLearningAndHomeFeedUseRealApis() {
        val seed = seedPublishedReadyTutorial()
        val token = bearer(seed.author)
        mockMvc.perform(
            patch("/api/tutorials/${seed.tutorialId}/progress")
                .header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"lastPositionMs":312000,"progressPercent":0.42,"currentStepIndex":6}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.progressPercent").value(0.42))

        mockMvc.perform(get("/api/me/continue-learning").header("Authorization", token))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.tutorialId").value(seed.tutorialId))
            .andExpect(jsonPath("$.data.lastPositionMs").value(312000))

        mockMvc.perform(get("/api/tutorials").param("sort", "RECOMMENDED").param("page", "1").param("size", "20"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.items[0].id").value(seed.tutorialId))
            .andExpect(jsonPath("$.data.items[0].stats.saveCount").value(0))
    }

    @Test
    fun progressValidationAndInvalidAuthorizationAreRejected() {
        val seed = seedPublishedReadyTutorial()
        val token = bearer(seed.author)
        mockMvc.perform(get("/api/tutorials/${seed.tutorialId}/workspace").header("Authorization", "Bearer bad"))
            .andExpect(status().isUnauthorized)
        mockMvc.perform(
            patch("/api/tutorials/${seed.tutorialId}/progress")
                .header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"lastPositionMs":-1,"progressPercent":0.5,"currentStepIndex":0}"""),
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(40070))
    }

    @Test
    fun uploadCoverAndAvatarCompleteUpdatePublicUrls() {
        val seed = seedPublishedReadyTutorial()
        val token = bearer(seed.author)
        createAndCompleteUpload(token, "IMAGE", "TUTORIAL", seed.tutorialId, "upload_cover", "cover.png", "/file/public/tutorials/${seed.tutorialId}/cover.png", "image/png")
        createAndCompleteUpload(token, "AVATAR", "USER", seed.author.id!!, "upload_avatar", "avatar.png", "/file/public/avatars/${seed.author.id}/avatar.png", "image/png")

        mockMvc.perform(get("/api/tutorials/${seed.tutorialId}/workspace").header("Authorization", token))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.tutorial.cover.url").value("/file/public/tutorials/${seed.tutorialId}/cover.png"))
            .andExpect(jsonPath("$.data.author.avatar.url").value("/file/public/avatars/${seed.author.id}/avatar.png"))
    }

    private fun createAndCompleteUpload(token: String, resourceType: String, ownerType: String, ownerId: Long, purpose: String, fileName: String, url: String, contentType: String) {
        val json = mockMvc.perform(
            post("/api/resources/upload-sessions")
                .header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"resourceType":"$resourceType","ownerType":"$ownerType","ownerId":$ownerId,"purpose":"$purpose","fileName":"$fileName","contentType":"$contentType","sha256":"$SHA"}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.url").value(url))
            .andReturn().response.contentAsString
        val uploadSessionId = objectMapper.readTree(json)["data"]["uploadSessionId"].asText()
        `when`(storageHeadClient.head(url)).thenReturn(StorageObjectHead(10, SHA, contentType))
        mockMvc.perform(post("/api/resources/upload-sessions/$uploadSessionId/complete").header("Authorization", token))
            .andExpect(status().isOk)
    }

    private fun seedPublishedReadyTutorial(): Seed {
        val unique = System.nanoTime().toString()
        val author = authFactory.createUserWithPassword("p0_$unique", "P0 Author", "p0_$unique@test.com", "123456")
        val community = communityFactory.createCommunity("P0 $unique", "p0-$unique", author.id!!)
        val tutorial = Tutorials(communityId = community.id!!, authorUserId = author.id!!, title = "P0 Tutorial", summary = "P0 Summary")
        tutorialsMapper.insert(tutorial)
        val video = Videos(tutorialId = tutorial.id!!, role = "PRIMARY", sortOrder = 0, playbackType = "HLS", status = "READY")
        videosMapper.insert(video)
        tutorialsMapper.updatePrimaryVideo(tutorial.id!!, video.id!!)
        videosMapper.markReady(video.id!!, "/file/public/videos/${video.id}/hls/master.m3u8", "/file/public/videos/${video.id}/poster/cover.jpg", java.time.OffsetDateTime.now())
        contentJdbc.update("UPDATE tutorials SET status = 'PUBLISHED', review_status = 'APPROVED', published_at = CURRENT_TIMESTAMP WHERE id = ?", tutorial.id)
        return Seed(author, tutorial.id!!)
    }

    private fun bearer(user: com.meow.auth.entity.User): String = tokenHelper.bearer(tokenHelper.createAccessToken(user, 3600))

    private fun anyCredentialRequest(): IssueResourceCredentialRequest =
        any(IssueResourceCredentialRequest::class.java)
            ?: IssueResourceCredentialRequest("oss:PutObject", "public", "dummy", "1", "upload_tutorial_source")

    private data class Seed(val author: com.meow.auth.entity.User, val tutorialId: Long)

    private companion object {
        const val SHA = "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb"
    }
}
