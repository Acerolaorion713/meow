package com.meow.tutorial.controller

import com.fasterxml.jackson.databind.ObjectMapper
import com.meow.auth.fixture.AuthTestDataFactory
import com.meow.common.exception.ApiErrorCodes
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
import org.hamcrest.Matchers.greaterThanOrEqualTo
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
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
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
    @Autowired @Qualifier("recordJdbcTemplate") private lateinit var recordJdbc: JdbcTemplate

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
        val uploadUrl = withAuthoringUnlocked(seed) {
            val createJson = mockMvc.perform(
                post("/api/resources/upload-sessions")
                    .header("Authorization", token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""{"resourceType":"TUTORIAL_SOURCE","ownerType":"TUTORIAL","ownerId":${seed.tutorialId},"purpose":"upload_tutorial_source","fileName":"tutorial.md","contentType":"text/markdown","sha256":"$SHA"}"""),
                )
                .andExpect(status().isOk)
                .andExpect(jsonPath("$.data.url").value("/file/private/tutorials/${seed.tutorialId}/source/tutorial.md"))
                .andReturn().response.contentAsString
            val data = objectMapper.readTree(createJson)["data"]
            val uploadUrl = data["url"].asText()
            storageService.putObject("private", "tutorials/${seed.tutorialId}/source/tutorial.md", ByteArrayInputStream("# hello".toByteArray()), "text/markdown", 7)
            `when`(storageHeadClient.head(uploadUrl)).thenReturn(StorageObjectHead(7, SHA, "text/markdown"))

            mockMvc.perform(post("/api/resources/upload-sessions/${data["uploadSessionId"].asText()}/complete").header("Authorization", token))
                .andExpect(status().isOk)
                .andExpect(jsonPath("$.data.status").value("COMPLETED"))
            uploadUrl
        }
        val tutorialAfterComplete = tutorialsMapper.findById(seed.tutorialId)
        assertThat(tutorialAfterComplete?.sourceUrl).isEqualTo(uploadUrl)
        assertThat(tutorialAfterComplete?.publicSourceUrl).isNull()

        val workspaceJson = mockMvc.perform(get("/api/tutorials/${seed.tutorialId}/workspace"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.source.url").value(org.hamcrest.Matchers.containsString("/file/private/tutorials/${seed.tutorialId}/source/tutorial.md?expires=")))
            .andExpect(jsonPath("$.data.source.url").value(org.hamcrest.Matchers.containsString("&sign=")))
            .andReturn().response.contentAsString
        val sourceUrl = objectMapper.readTree(workspaceJson)["data"]["source"]["url"].asText()
        assertThat(sourceUrl).isNotEqualTo(uploadUrl)
        assertThat(sourceUrl).startsWith(uploadUrl)

        val sourceResult = mockMvc.perform(get(sourceUrl))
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
        createAndCompleteUpload(token, "AVATAR", "USER", seed.author.id!!, "upload_avatar", "avatar.png", "/file/public/avatars/${seed.author.id}/avatar.png", "image/png")
        mockMvc.perform(
            patch("/api/profile")
                .header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"avatarUrl":"/file/public/avatars/${seed.author.id}/avatar.png"}"""),
        ).andExpect(status().isOk)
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
            .andExpect(jsonPath("$.data.author.avatar.resourceId").isNumber)
            .andExpect(jsonPath("$.data.author.avatar.url").value("/file/public/avatars/${seed.author.id}/avatar.png"))

        mockMvc.perform(get("/api/tutorials").param("keyword", seed.summary).param("sort", "RECOMMENDED").param("page", "1").param("size", "20"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.items[0].id").value(seed.tutorialId))
            .andExpect(jsonPath("$.data.items[0].stats.saveCount").value(0))
    }

    @Test
    fun interactionsCommentsAndStatsAreReflectedInHomeAndWorkspace() {
        val seed = seedPublishedReadyTutorial()
        val viewer = authFactory.createUserWithPassword("p0_viewer_${System.nanoTime()}", "P0 Viewer", "p0_viewer_${System.nanoTime()}@test.com", "123456")
        val viewerToken = bearer(viewer)

        mockMvc.perform(post("/api/tutorials/${seed.tutorialId}/like"))
            .andExpect(status().isUnauthorized)
        mockMvc.perform(post("/api/tutorials/${seed.tutorialId}/like").header("Authorization", "Bearer bad"))
            .andExpect(status().isUnauthorized)
        mockMvc.perform(post("/api/tutorials/999999/like").header("Authorization", viewerToken))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.NOT_FOUND))

        mockMvc.perform(post("/api/tutorials/${seed.tutorialId}/like").header("Authorization", viewerToken))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.liked").value(true))
            .andExpect(jsonPath("$.data.likeCount").value(1))
        mockMvc.perform(post("/api/tutorials/${seed.tutorialId}/like").header("Authorization", viewerToken))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.likeCount").value(1))
        mockMvc.perform(post("/api/tutorials/${seed.tutorialId}/save").header("Authorization", viewerToken))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.saved").value(true))
            .andExpect(jsonPath("$.data.saveCount").value(1))
        mockMvc.perform(post("/api/users/${seed.author.id}/follow").header("Authorization", viewerToken))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.followed").value(true))
            .andExpect(jsonPath("$.data.followerCount").value(1))
        mockMvc.perform(post("/api/users/${viewer.id}/follow").header("Authorization", viewerToken))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.SELF_OPERATION_NOT_ALLOWED))

        val topJson = mockMvc.perform(
            post("/api/tutorials/${seed.tutorialId}/comments")
                .header("Authorization", viewerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"content":"first comment"}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.parentId").doesNotExist())
            .andExpect(jsonPath("$.data.rootId").isNumber)
            .andExpect(jsonPath("$.data.replies.length()").value(0))
            .andReturn().response.contentAsString
        val topId = objectMapper.readTree(topJson)["data"]["id"].asLong()
        assertThat(objectMapper.readTree(topJson)["data"]["rootId"].asLong()).isEqualTo(topId)
        val replyJson = mockMvc.perform(
            post("/api/tutorials/${seed.tutorialId}/comments")
                .header("Authorization", viewerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"content":"reply one","parentId":$topId}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.parentId").value(topId))
            .andExpect(jsonPath("$.data.rootId").value(topId))
            .andExpect(jsonPath("$.data.replies.length()").value(0))
            .andReturn().response.contentAsString
        val replyId = objectMapper.readTree(replyJson)["data"]["id"].asLong()
        mockMvc.perform(
            post("/api/tutorials/${seed.tutorialId}/comments")
                .header("Authorization", viewerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"content":"nested reply","parentId":$replyId,"rootId":999999}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.parentId").value(replyId))
            .andExpect(jsonPath("$.data.rootId").value(topId))
            .andExpect(jsonPath("$.data.replies.length()").value(0))
        mockMvc.perform(
            post("/api/tutorials/${seed.tutorialId}/comments")
                .header("Authorization", viewerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"content":" ","parentId":$topId}"""),
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.COMMENT_CONTENT_INVALID))
        mockMvc.perform(
            post("/api/tutorials/${seed.tutorialId}/comments")
                .header("Authorization", viewerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"content":"bad parent","parentId":999999}"""),
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.COMMENT_PARENT_INVALID))
        val otherSeed = seedPublishedReadyTutorial()
        val otherTopJson = mockMvc.perform(
            post("/api/tutorials/${otherSeed.tutorialId}/comments")
                .header("Authorization", viewerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"content":"other top"}"""),
        )
            .andExpect(status().isOk)
            .andReturn().response.contentAsString
        val otherTopId = objectMapper.readTree(otherTopJson)["data"]["id"].asLong()
        mockMvc.perform(
            post("/api/tutorials/${seed.tutorialId}/comments")
                .header("Authorization", viewerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"content":"cross tutorial parent","parentId":$otherTopId}"""),
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.COMMENT_PARENT_INVALID))

        mockMvc.perform(get("/api/tutorials/${seed.tutorialId}/comments"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.items[0].id").value(topId))
            .andExpect(jsonPath("$.data.items[0].parentId").doesNotExist())
            .andExpect(jsonPath("$.data.items[0].rootId").value(topId))
            .andExpect(jsonPath("$.data.items[0].replyCount").value(2))
            .andExpect(jsonPath("$.data.items[0].replies.length()").value(2))
            .andExpect(jsonPath("$.data.items[0].replies[0].parentId").value(topId))
            .andExpect(jsonPath("$.data.items[0].replies[0].rootId").value(topId))
            .andExpect(jsonPath("$.data.items[0].replies[1].parentId").value(replyId))
            .andExpect(jsonPath("$.data.items[0].replies[1].rootId").value(topId))
        mockMvc.perform(get("/api/tutorials/${seed.tutorialId}/comments").header("Authorization", "Bearer bad"))
            .andExpect(status().isUnauthorized)

        mockMvc.perform(get("/api/tutorials").header("Authorization", viewerToken).param("keyword", seed.summary).param("page", "1").param("size", "20"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.items[0].stats.likeCount").value(1))
            .andExpect(jsonPath("$.data.items[0].stats.saveCount").value(1))
            .andExpect(jsonPath("$.data.items[0].stats.commentCount").value(3))
            .andExpect(jsonPath("$.data.items[0].viewerState.liked").value(true))
            .andExpect(jsonPath("$.data.items[0].viewerState.saved").value(true))

        mockMvc.perform(get("/api/tutorials/${seed.tutorialId}/workspace").header("Authorization", viewerToken))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.tutorial.stats.likeCount").value(1))
            .andExpect(jsonPath("$.data.tutorial.stats.saveCount").value(1))
            .andExpect(jsonPath("$.data.tutorial.stats.commentCount").value(3))
            .andExpect(jsonPath("$.data.viewerState.liked").value(true))
            .andExpect(jsonPath("$.data.viewerState.saved").value(true))
            .andExpect(jsonPath("$.data.author.followed").value(true))
            .andExpect(jsonPath("$.data.author.followerCount").value(1))

        mockMvc.perform(delete("/api/tutorials/${seed.tutorialId}/like").header("Authorization", viewerToken))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.liked").value(false))
            .andExpect(jsonPath("$.data.likeCount").value(0))
        mockMvc.perform(delete("/api/tutorials/${seed.tutorialId}/save").header("Authorization", viewerToken))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.saved").value(false))
            .andExpect(jsonPath("$.data.saveCount").value(0))
        mockMvc.perform(delete("/api/users/${seed.author.id}/follow").header("Authorization", viewerToken))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.followed").value(false))
            .andExpect(jsonPath("$.data.followerCount").value(0))
    }

    @Test
    fun tutorialNotePersistsAndAppearsInProfileNotes() {
        val seed = seedPublishedReadyTutorial()
        val viewer = authFactory.createUserWithPassword("note_viewer_${System.nanoTime()}", "Note Viewer", "note_viewer_${System.nanoTime()}@test.com", "123456")
        val viewerToken = bearer(viewer)

        mockMvc.perform(get("/api/tutorials/${seed.tutorialId}/note").header("Authorization", viewerToken))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data").isEmpty)

        mockMvc.perform(
            put("/api/tutorials/${seed.tutorialId}/note")
                .header("Authorization", viewerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"content":"# note title\n\nremember this detail","contentType":"MARKDOWN"}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.tutorialId").value(seed.tutorialId))
            .andExpect(jsonPath("$.data.content").value("# note title\n\nremember this detail"))
            .andExpect(jsonPath("$.data.contentType").value("MARKDOWN"))

        mockMvc.perform(get("/api/tutorials/${seed.tutorialId}/note").header("Authorization", viewerToken))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.tutorialId").value(seed.tutorialId))
            .andExpect(jsonPath("$.data.content").value("# note title\n\nremember this detail"))

        mockMvc.perform(get("/api/profile/notes").header("Authorization", viewerToken))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.total").value(1))
            .andExpect(jsonPath("$.data.items[0].tutorialId").value(seed.tutorialId))
            .andExpect(jsonPath("$.data.items[0].tutorial.title").value(seed.title))

        mockMvc.perform(
            put("/api/tutorials/${seed.tutorialId}/note")
                .header("Authorization", viewerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"content":"","contentType":"MARKDOWN"}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data").isEmpty)

        mockMvc.perform(get("/api/profile/notes").header("Authorization", viewerToken))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.total").value(0))
    }

    @Test
    fun profileNotesSupportDeleteBatchDeleteAndClear() {
        val first = seedPublishedReadyTutorial()
        val second = seedPublishedReadyTutorial()
        val third = seedPublishedReadyTutorial()
        val viewer = authFactory.createUserWithPassword("note_manage_${System.nanoTime()}", "Note Manager", "note_manage_${System.nanoTime()}@test.com", "123456")
        val token = bearer(viewer)

        listOf(first.tutorialId, second.tutorialId, third.tutorialId).forEachIndexed { index, tutorialId ->
            mockMvc.perform(
                put("/api/tutorials/$tutorialId/note")
                    .header("Authorization", token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""{"content":"note ${index + 1}","contentType":"MARKDOWN"}"""),
            )
                .andExpect(status().isOk)
        }

        mockMvc.perform(delete("/api/profile/notes/tutorials/${first.tutorialId}").header("Authorization", token))
            .andExpect(status().isOk)

        mockMvc.perform(get("/api/profile/notes").header("Authorization", token))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.total").value(2))
            .andExpect(jsonPath("$.data.items[?(@.tutorialId == ${first.tutorialId})]").doesNotExist())

        mockMvc.perform(
            post("/api/profile/notes/batch-delete")
                .header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"tutorialIds":[${second.tutorialId}]}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.deletedCount").value(1))

        mockMvc.perform(get("/api/profile/notes").header("Authorization", token))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.total").value(1))
            .andExpect(jsonPath("$.data.items[0].tutorialId").value(third.tutorialId))

        mockMvc.perform(delete("/api/profile/notes").header("Authorization", token))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.deletedCount").value(1))

        mockMvc.perform(get("/api/profile/notes").header("Authorization", token))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.total").value(0))
    }

    @Test
    fun commentDeleteSupportsAuthorAdminAndSubtreeRemoval() {
        val seed = seedPublishedReadyTutorial()
        val author = authFactory.createUserWithPassword("comment_author_${System.nanoTime()}", "Comment Author", "comment_author_${System.nanoTime()}@test.com", "123456")
        val otherUser = authFactory.createUserWithPassword("comment_other_${System.nanoTime()}", "Comment Other", "comment_other_${System.nanoTime()}@test.com", "123456")
        val admin = authFactory.createUserWithPassword("comment_admin_${System.nanoTime()}", "Comment Admin", "comment_admin_${System.nanoTime()}@test.com", "123456", role = "ADMIN")
        val authorToken = bearer(author)
        val otherToken = bearer(otherUser)
        val adminToken = bearer(admin)

        val topJson = mockMvc.perform(
            post("/api/tutorials/${seed.tutorialId}/comments")
                .header("Authorization", authorToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"content":"top comment"}"""),
        )
            .andExpect(status().isOk)
            .andReturn().response.contentAsString
        val topId = objectMapper.readTree(topJson)["data"]["id"].asLong()

        val replyJson = mockMvc.perform(
            post("/api/tutorials/${seed.tutorialId}/comments")
                .header("Authorization", authorToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"content":"reply comment","parentId":$topId}"""),
        )
            .andExpect(status().isOk)
            .andReturn().response.contentAsString
        val replyId = objectMapper.readTree(replyJson)["data"]["id"].asLong()

        val nestedJson = mockMvc.perform(
            post("/api/tutorials/${seed.tutorialId}/comments")
                .header("Authorization", authorToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"content":"nested comment","parentId":$replyId}"""),
        )
            .andExpect(status().isOk)
            .andReturn().response.contentAsString
        val nestedId = objectMapper.readTree(nestedJson)["data"]["id"].asLong()

        mockMvc.perform(delete("/api/tutorials/${seed.tutorialId}/comments/$replyId").header("Authorization", otherToken))
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.FORBIDDEN))

        mockMvc.perform(delete("/api/tutorials/${seed.tutorialId}/comments/$replyId").header("Authorization", authorToken))
            .andExpect(status().isOk)

        assertThat(contentJdbc.queryForObject("SELECT COUNT(1) FROM comments WHERE id IN (?, ?) AND deleted_at IS NOT NULL", Long::class.java, replyId, nestedId))
            .isEqualTo(2)

        mockMvc.perform(get("/api/tutorials/${seed.tutorialId}/comments"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.items[0].id").value(topId))
            .andExpect(jsonPath("$.data.items[0].replyCount").value(0))
            .andExpect(jsonPath("$.data.items[0].replies.length()").value(0))

        mockMvc.perform(delete("/api/tutorials/${seed.tutorialId}/comments/$topId").header("Authorization", adminToken))
            .andExpect(status().isOk)

        mockMvc.perform(get("/api/tutorials/${seed.tutorialId}/comments"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.total").value(0))
            .andExpect(jsonPath("$.data.items.length()").value(0))

        assertThat(contentJdbc.queryForObject("SELECT COUNT(1) FROM comments WHERE tutorial_id = ? AND deleted_at IS NOT NULL", Long::class.java, seed.tutorialId))
            .isEqualTo(3)
    }

    @Test
    fun watchHistoryPersistsAndSupportsProfileDeletionApis() {
        val first = seedPublishedReadyTutorial()
        val second = seedPublishedReadyTutorial()
        val viewer = authFactory.createUserWithPassword("history_viewer_${System.nanoTime()}", "History Viewer", "history_viewer_${System.nanoTime()}@test.com", "123456")
        val token = bearer(viewer)

        mockMvc.perform(get("/api/tutorials/${first.tutorialId}/workspace").header("Authorization", token))
            .andExpect(status().isOk)
        mockMvc.perform(
            patch("/api/tutorials/${first.tutorialId}/progress")
                .header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"lastPositionMs":125000,"progressPercent":0.42,"currentStepIndex":2}"""),
        )
            .andExpect(status().isOk)
        mockMvc.perform(get("/api/tutorials/${second.tutorialId}/workspace").header("Authorization", token))
            .andExpect(status().isOk)

        assertThat(recordJdbc.queryForObject("SELECT COUNT(1) FROM watch_history WHERE user_id = ?", Long::class.java, viewer.id!!))
            .isEqualTo(2)
        assertThat(recordJdbc.queryForObject("SELECT position_ms FROM watch_history WHERE user_id = ? AND tutorial_id = ?", Long::class.java, viewer.id!!, first.tutorialId))
            .isEqualTo(125000)

        mockMvc.perform(get("/api/profile/history").header("Authorization", token))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.total").value(2))
            .andExpect(jsonPath("$.data.items[0].tutorialId").value(second.tutorialId))
            .andExpect(jsonPath("$.data.items[1].tutorialId").value(first.tutorialId))
            .andExpect(jsonPath("$.data.items[1].positionMs").value(125000))
            .andExpect(jsonPath("$.data.items[1].currentStepIndex").value(2))

        mockMvc.perform(delete("/api/profile/history/tutorials/${first.tutorialId}").header("Authorization", token))
            .andExpect(status().isOk)
        mockMvc.perform(get("/api/profile/history").header("Authorization", token))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.total").value(1))
            .andExpect(jsonPath("$.data.items[?(@.tutorialId == ${first.tutorialId})]").doesNotExist())

        mockMvc.perform(
            post("/api/profile/history/batch-delete")
                .header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"tutorialIds":[${second.tutorialId}]}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.deletedCount").value(1))

        mockMvc.perform(get("/api/profile/history").header("Authorization", token))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.total").value(0))

        mockMvc.perform(get("/api/tutorials/${first.tutorialId}/workspace").header("Authorization", token))
            .andExpect(status().isOk)
        mockMvc.perform(get("/api/tutorials/${second.tutorialId}/workspace").header("Authorization", token))
            .andExpect(status().isOk)

        mockMvc.perform(delete("/api/profile/history").header("Authorization", token))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.deletedCount").value(2))
        mockMvc.perform(get("/api/profile/history").header("Authorization", token))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.total").value(0))
    }

    @Test
    fun resourceControlPlaneSupportsPublicAndPrivateResources() {
        val seed = seedPublishedReadyTutorial()
        val token = bearer(seed.author)
        val coverResourceId = withAuthoringUnlocked(seed) {
            createAndCompleteUpload(token, "IMAGE", "TUTORIAL", seed.tutorialId, "upload_cover", "cover.png", "/file/public/tutorials/${seed.tutorialId}/cover.png", "image/png")
        }

        mockMvc.perform(get("/api/resources/$coverResourceId"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.id").value(coverResourceId))
            .andExpect(jsonPath("$.data.status").value("READY"))
            .andExpect(jsonPath("$.data.url").value("/file/public/tutorials/${seed.tutorialId}/cover.png"))
        mockMvc.perform(post("/api/resources/$coverResourceId/access-url"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.url").value("/file/public/tutorials/${seed.tutorialId}/cover.png"))

        unlockAuthoring(seed)
        val sourceJson = mockMvc.perform(
            post("/api/resources/upload-sessions")
                .header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"resourceType":"VIDEO","ownerType":"TUTORIAL","ownerId":${seed.tutorialId},"purpose":"upload_source_video","fileName":"source.mp4","contentType":"video/mp4","sha256":"$SHA"}"""),
        )
            .andExpect(status().isOk)
            .andReturn().response.contentAsString
        val sourceData = objectMapper.readTree(sourceJson)["data"]
        val privateResourceId = sourceData["resourceId"].asLong()
        `when`(storageHeadClient.head(sourceData["url"].asText())).thenReturn(StorageObjectHead(10, SHA, "video/mp4"))
        mockMvc.perform(post("/api/resources/upload-sessions/${sourceData["uploadSessionId"].asText()}/complete").header("Authorization", token))
            .andExpect(status().isOk)
        publishSeed(seed)

        mockMvc.perform(get("/api/resources/$privateResourceId"))
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.ACCESS_TOKEN_MISSING))
        val other = authFactory.createUserWithPassword("p0_resource_other_${System.nanoTime()}", "Other", "p0_resource_other_${System.nanoTime()}@test.com", "123456")
        mockMvc.perform(get("/api/resources/$privateResourceId").header("Authorization", bearer(other)))
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.FORBIDDEN))
        mockMvc.perform(post("/api/resources/$privateResourceId/access-url").header("Authorization", token))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.url").value(org.hamcrest.Matchers.containsString("?expires=")))
            .andExpect(jsonPath("$.data.url").value(org.hamcrest.Matchers.containsString("&sign=")))

        mockMvc.perform(delete("/api/resources/$privateResourceId").header("Authorization", bearer(other)))
            .andExpect(status().isForbidden)
        mockMvc.perform(delete("/api/resources/$privateResourceId").header("Authorization", token))
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.STATUS_INVALID))
    }

    @Test
    fun continueLearningShouldNotDependOnFirstHomePageLimit() {
        val unique = System.nanoTime().toString()
        val author = authFactory.createUserWithPassword("p0_many_$unique", "P0 Many", "p0_many_$unique@test.com", "123456")
        val community = communityFactory.createCommunity("P0 Many $unique", "p0-many-$unique", author.id!!)
        val target = seedPublishedReadyTutorial(author, community.id!!, "Older Target", "target summary")
        contentJdbc.update("UPDATE tutorials SET published_at = '2020-01-01T00:00:00Z' WHERE id = ?", target.tutorialId)
        repeat(101) { index ->
            seedPublishedReadyTutorial(author, community.id!!, "Fresh $index", "fresh summary")
        }
        recordJdbc.update(
            """
            INSERT INTO user_tutorial_progress (user_id, tutorial_id, last_position_ms, progress_percent, current_step_index, first_viewed_at, last_viewed_at, status)
            VALUES (?, ?, 456000, 0.66, 7, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'IN_PROGRESS')
            """.trimIndent(),
            author.id!!,
            target.tutorialId,
        )

        mockMvc.perform(get("/api/me/continue-learning").header("Authorization", bearer(author)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.tutorialId").value(target.tutorialId))
            .andExpect(jsonPath("$.data.lastPositionMs").value(456000))
    }

    @Test
    fun workspaceShouldReturnSignedPrivateSourceUrlWhenPublicSourceMissing() {
        val seed = seedPublishedReadyTutorial()
        val privateSourceUrl = "/file/private/tutorials/${seed.tutorialId}/source/tutorial.md"
        contentJdbc.update(
            "UPDATE tutorials SET source_url = ?, public_source_url = NULL, source_updated_at = CURRENT_TIMESTAMP, public_source_updated_at = NULL WHERE id = ?",
            privateSourceUrl,
            seed.tutorialId,
        )
        storageService.putObject("private", "tutorials/${seed.tutorialId}/source/tutorial.md", ByteArrayInputStream("# signed".toByteArray()), "text/markdown", 8)

        val body = mockMvc.perform(get("/api/tutorials/${seed.tutorialId}/workspace"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.source.url").value(org.hamcrest.Matchers.containsString("$privateSourceUrl?expires=")))
            .andExpect(jsonPath("$.data.source.url").value(org.hamcrest.Matchers.containsString("&sign=")))
            .andReturn()
            .response
            .contentAsString
        val sourceUrl = objectMapper.readTree(body)["data"]["source"]["url"].asText()
        assertThat(sourceUrl).isNotEqualTo(privateSourceUrl)

        val sourceResult = mockMvc.perform(get(sourceUrl))
            .andExpect(status().isOk)
            .andReturn()
        mockMvc.perform(asyncDispatch(sourceResult))
            .andExpect(status().isOk)
            .andExpect(content().string("# signed"))
    }

    @Test
    fun workspaceShouldPreferPublicSourceUrlOverPrivateSourceUrl() {
        val seed = seedPublishedReadyTutorial()
        val publicSourceUrl = "/file/public/tutorials/${seed.tutorialId}/source/tutorial.md"
        contentJdbc.update(
            "UPDATE tutorials SET source_url = ?, public_source_url = ?, source_updated_at = CURRENT_TIMESTAMP, public_source_updated_at = CURRENT_TIMESTAMP WHERE id = ?",
            "/file/private/tutorials/${seed.tutorialId}/source/tutorial.md",
            publicSourceUrl,
            seed.tutorialId,
        )

        mockMvc.perform(get("/api/tutorials/${seed.tutorialId}/workspace"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.source.url").value(publicSourceUrl))
    }

    @Test
    fun publicEntrypointsShouldHideRejectedOrNonReadyTutorials() {
        val rejected = seedPublishedReadyTutorial()
        val processing = seedPublishedReadyTutorial()
        val missingPlayback = seedPublishedReadyTutorial()
        contentJdbc.update("UPDATE tutorials SET review_status = 'REJECTED' WHERE id = ?", rejected.tutorialId)
        val processingVideoId = tutorialsMapper.findById(processing.tutorialId)?.primaryVideoId!!
        contentJdbc.update("UPDATE videos SET status = 'PROCESSING' WHERE id = ?", processingVideoId)
        val missingPlaybackVideoId = tutorialsMapper.findById(missingPlayback.tutorialId)?.primaryVideoId!!
        contentJdbc.update("UPDATE videos SET playback_url = NULL WHERE id = ?", missingPlaybackVideoId)

        val body = mockMvc.perform(get("/api/tutorials").param("page", "1").param("size", "20"))
            .andExpect(status().isOk)
            .andReturn().response.contentAsString
        val ids = objectMapper.readTree(body)["data"]["items"].map { it["id"].asLong() }

        assertThat(ids).doesNotContain(rejected.tutorialId, processing.tutorialId, missingPlayback.tutorialId)
        mockMvc.perform(get("/api/tutorials/${rejected.tutorialId}/workspace"))
            .andExpect(status().isNotFound)
        mockMvc.perform(get("/api/tutorials/${processing.tutorialId}/workspace"))
            .andExpect(status().isNotFound)
        mockMvc.perform(get("/api/tutorials/${missingPlayback.tutorialId}/workspace"))
            .andExpect(status().isNotFound)
    }

    @Test
    fun profileRecordsAndInteractionsShouldHideWithdrawnTutorialsWithoutDeletingRecords() {
        val hidden = seedPublishedReadyTutorial()
        val visible = seedPublishedReadyTutorial(hidden.author, contentJdbc.queryForObject("SELECT community_id FROM tutorials WHERE id = ?", Long::class.java, hidden.tutorialId)!!, "Visible ${System.nanoTime()}", "visible profile keyword")
        val viewer = authFactory.createUserWithPassword("p0_profile_viewer_${System.nanoTime()}", "Profile Viewer", "p0_profile_viewer_${System.nanoTime()}@test.com", "123456")
        val viewerToken = bearer(viewer)
        val authorToken = bearer(hidden.author)

        createProfileRecords(viewerToken, hidden.tutorialId)
        createProfileRecords(viewerToken, visible.tutorialId)
        assertProfileContains(viewerToken, hidden.tutorialId, expectedTotal = 2)
        assertProfileContains(viewerToken, visible.tutorialId, expectedTotal = 2)

        mockMvc.perform(post("/api/me/tutorials/${hidden.tutorialId}/withdraw-to-draft").header("Authorization", authorToken))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.status").value("DRAFT"))
            .andExpect(jsonPath("$.data.reviewStatus").value("DRAFT"))

        assertProfileDoesNotContain(viewerToken, hidden.tutorialId, expectedTotal = 1)
        assertProfileContains(viewerToken, visible.tutorialId, expectedTotal = 1)
        mockMvc.perform(get("/api/profile/saves?keyword=${hidden.title}").header("Authorization", viewerToken))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.total").value(0))
        mockMvc.perform(get("/api/profile/saves?keyword=visible profile keyword").header("Authorization", viewerToken))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.total").value(1))
            .andExpect(jsonPath("$.data.items[0].tutorialId").value(visible.tutorialId))

        assertRecordsExist(viewer.id!!, hidden.tutorialId)
        mockMvc.perform(get("/api/tutorials/${hidden.tutorialId}/workspace"))
            .andExpect(status().isNotFound)
        mockMvc.perform(get("/api/tutorials/${hidden.tutorialId}/workspace").header("Authorization", authorToken))
            .andExpect(status().isNotFound)
        assertNonPublicInteractionsRejected(viewerToken, hidden.tutorialId)
    }

    @Test
    fun publicEntrypointsShouldAllowHistoricalReadyVideosWithoutDuration() {
        val unique = "historical-duration-${System.nanoTime()}"
        val author = authFactory.createUserWithPassword("p0_duration_$unique", "Duration Author", "p0_duration_$unique@test.com", "123456")
        val community = communityFactory.createCommunity("Duration $unique", "duration-$unique", author.id!!)
        val nullDuration = seedPublishedReadyTutorial(author, community.id!!, "Null Duration $unique", unique)
        val zeroDuration = seedPublishedReadyTutorial(author, community.id!!, "Zero Duration $unique", unique)
        val nullDurationVideoId = tutorialsMapper.findById(nullDuration.tutorialId)?.primaryVideoId!!
        val zeroDurationVideoId = tutorialsMapper.findById(zeroDuration.tutorialId)?.primaryVideoId!!
        contentJdbc.update("UPDATE videos SET duration_ms = NULL WHERE id = ?", nullDurationVideoId)
        contentJdbc.update("UPDATE videos SET duration_ms = 0 WHERE id = ?", zeroDurationVideoId)

        val homeBody = mockMvc.perform(get("/api/tutorials").param("keyword", unique).param("page", "1").param("size", "100"))
            .andExpect(status().isOk)
            .andReturn().response.contentAsString
        val items = objectMapper.readTree(homeBody)["data"]["items"]
        val ids = items.map { it["id"].asLong() }
        assertThat(ids).contains(nullDuration.tutorialId, zeroDuration.tutorialId)
        val nullDurationItem = items.first { it["id"].asLong() == nullDuration.tutorialId }
        assertThat(nullDurationItem["durationMs"].isNull).isTrue()
        val communityId = contentJdbc.queryForObject(
            "SELECT community_id FROM tutorials WHERE id = ?",
            Long::class.java,
            nullDuration.tutorialId,
        )!!

        mockMvc.perform(get("/api/communities/$communityId/tutorials").param("page", "1").param("size", "20"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.total").value(greaterThanOrEqualTo(1)))
            .andExpect(jsonPath("$.data.items[?(@.id == ${nullDuration.tutorialId})]").exists())
            .andExpect(jsonPath("$.data.items[?(@.id == ${nullDuration.tutorialId})][0].durationMs").doesNotExist())
        mockMvc.perform(get("/api/search").param("q", nullDuration.title).param("type", "TUTORIAL"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.items[?(@.tutorial.id == ${nullDuration.tutorialId})]").exists())
            .andExpect(jsonPath("$.data.items[?(@.tutorial.id == ${nullDuration.tutorialId})][0].tutorial.durationMs").doesNotExist())
        mockMvc.perform(get("/api/users/${nullDuration.author.id}/tutorials").param("page", "1").param("size", "20"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.total").value(greaterThanOrEqualTo(1)))
            .andExpect(jsonPath("$.data.items[?(@.id == ${nullDuration.tutorialId})]").exists())
            .andExpect(jsonPath("$.data.items[?(@.id == ${nullDuration.tutorialId})][0].durationMs").doesNotExist())

        mockMvc.perform(get("/api/tutorials/${nullDuration.tutorialId}/workspace"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.tutorial.durationMs").doesNotExist())
        mockMvc.perform(get("/api/tutorials/${zeroDuration.tutorialId}/workspace"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.tutorial.durationMs").value(0))
    }

    @Test
    fun progressValidationAndInvalidAuthorizationAreRejected() {
        val seed = seedPublishedReadyTutorial()
        val token = bearer(seed.author)
        mockMvc.perform(get("/api/tutorials/${seed.tutorialId}/workspace").header("Authorization", "Bearer bad"))
            .andExpect(status().isUnauthorized)
        mockMvc.perform(
            patch("/api/tutorials/${seed.tutorialId}/progress")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"lastPositionMs":1,"progressPercent":0.5,"currentStepIndex":0}"""),
        )
            .andExpect(status().isUnauthorized)
        mockMvc.perform(
            patch("/api/tutorials/${seed.tutorialId}/progress")
                .header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"lastPositionMs":-1,"progressPercent":0.5,"currentStepIndex":0}"""),
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.PROGRESS_PAYLOAD_INVALID))
        mockMvc.perform(
            patch("/api/tutorials/${seed.tutorialId}/progress")
                .header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"lastPositionMs":1,"progressPercent":1.01,"currentStepIndex":0}"""),
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.PROGRESS_PAYLOAD_INVALID))
        mockMvc.perform(
            patch("/api/tutorials/${seed.tutorialId}/progress")
                .header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"lastPositionMs":1,"progressPercent":0.5,"currentStepIndex":-1}"""),
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.PROGRESS_PAYLOAD_INVALID))
    }

    @Test
    fun uploadCoverAndAvatarCompleteUpdatePublicUrls() {
        val seed = seedPublishedReadyTutorial()
        val token = bearer(seed.author)
        withAuthoringUnlocked(seed) {
            createAndCompleteUpload(token, "IMAGE", "TUTORIAL", seed.tutorialId, "upload_cover", "cover.png", "/file/public/tutorials/${seed.tutorialId}/cover.png", "image/png")
        }
        createAndCompleteUpload(token, "AVATAR", "USER", seed.author.id!!, "upload_avatar", "avatar.png", "/file/public/avatars/${seed.author.id}/avatar.png", "image/png")
        mockMvc.perform(
            patch("/api/profile")
                .header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"avatarUrl":"/file/public/avatars/${seed.author.id}/avatar.png"}"""),
        ).andExpect(status().isOk)

        mockMvc.perform(get("/api/tutorials/${seed.tutorialId}/workspace").header("Authorization", token))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.tutorial.cover.url").value("/file/public/tutorials/${seed.tutorialId}/cover.png"))
            .andExpect(jsonPath("$.data.author.avatar.url").value("/file/public/avatars/${seed.author.id}/avatar.png"))
    }

    @Test
    fun resourceUploadSessionShouldRejectUnauthorizedSourceCoverAndAvatarUploads() {
        val seed = seedPublishedReadyTutorial()
        val other = authFactory.createUserWithPassword("p0_other_${System.nanoTime()}", "Other", "p0_other_${System.nanoTime()}@test.com", "123456")
        val otherToken = bearer(other)

        mockMvc.perform(
            post("/api/resources/upload-sessions")
                .header("Authorization", otherToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"resourceType":"TUTORIAL_SOURCE","ownerType":"TUTORIAL","ownerId":${seed.tutorialId},"purpose":"upload_tutorial_source","fileName":"tutorial.md","contentType":"text/markdown","sha256":"$SHA"}"""),
        )
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.FORBIDDEN))

        mockMvc.perform(
            post("/api/resources/upload-sessions")
                .header("Authorization", otherToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"resourceType":"IMAGE","ownerType":"TUTORIAL","ownerId":${seed.tutorialId},"purpose":"upload_cover","fileName":"cover.png","contentType":"image/png","sha256":"$SHA"}"""),
        )
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.FORBIDDEN))

        mockMvc.perform(
            post("/api/resources/upload-sessions")
                .header("Authorization", otherToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"resourceType":"AVATAR","ownerType":"USER","ownerId":${seed.author.id},"purpose":"upload_avatar","fileName":"avatar.png","contentType":"image/png","sha256":"$SHA"}"""),
        )
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.FORBIDDEN))
    }

    @Test
    fun homeFeedShouldSupportPaginationKeywordAndRejectInvalidAuthAndSort() {
        val unique = System.nanoTime().toString()
        val author = authFactory.createUserWithPassword("p0_home_$unique", "Home Author", "p0_home_$unique@test.com", "123456")
        val community = communityFactory.createCommunity("P0 Home $unique", "p0-home-$unique", author.id!!)
        val keyword = "needle-$unique"
        val alpha = seedPublishedReadyTutorial(author, community.id!!, "Alpha Kotlin", "$keyword summary")
        seedPublishedReadyTutorial(author, community.id!!, "Beta Java", "plain summary")
        seedPublishedReadyTutorial(author, community.id!!, "Gamma Rust", "plain summary")

        mockMvc.perform(get("/api/tutorials").param("page", "1").param("size", "2"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.items.length()").value(2))
            .andExpect(jsonPath("$.data.total").value(greaterThanOrEqualTo(3)))
            .andExpect(jsonPath("$.data.hasNext").value(true))

        val keywordBody = mockMvc.perform(get("/api/tutorials").param("keyword", keyword).param("page", "1").param("size", "20"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.items[0].id").value(alpha.tutorialId))
            .andReturn()
            .response
            .contentAsString
        assertThat(keywordBody).doesNotContain("Beta Java").doesNotContain("Gamma Rust")

        mockMvc.perform(get("/api/tutorials").header("Authorization", "Bearer invalid"))
            .andExpect(status().isUnauthorized)

        mockMvc.perform(get("/api/tutorials").param("sort", "BAD_SORT"))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.PARAM_INVALID))
    }

    @Test
    fun homeFeedHotAndRecommendedShouldHaveObservableDifferentOrdering() {
        val unique = System.nanoTime().toString()
        val author = authFactory.createUserWithPassword("p0_sort_$unique", "Sort Author", "p0_sort_$unique@test.com", "123456")
        val community = communityFactory.createCommunity("P0 Sort $unique", "p0-sort-$unique", author.id!!)
        val seeds = (0 until 8).map { index ->
            seedPublishedReadyTutorial(author, community.id!!, "Sort $index", "sort summary $unique $index")
        }
        seeds.forEach { seed ->
            contentJdbc.update(
                "INSERT INTO comments (tutorial_id, author_user_id, content, status) VALUES (?, ?, ?, 'NORMAL')",
                seed.tutorialId,
                author.id!!,
                "same hot score",
            )
        }
        val baseRecommendedOrder = seeds.sortedWith(compareBy<Seed> { it.tutorialId % 7 }.thenByDescending { it.tutorialId })
        val base = java.time.OffsetDateTime.parse("2026-01-01T00:00:00Z")
        val publishedRank = mutableMapOf<Long, Int>()
        baseRecommendedOrder.forEachIndexed { index, seed ->
            publishedRank[seed.tutorialId] = index
            contentJdbc.update("UPDATE tutorials SET published_at = ? WHERE id = ?", base.plusSeconds(index.toLong()), seed.tutorialId)
        }
        val recommendedOrder = seeds.sortedWith(
            compareBy<Seed> { it.tutorialId % 7 }
                .thenByDescending { publishedRank[it.tutorialId] ?: 0 }
                .thenByDescending { it.tutorialId },
        )

        fun homeIds(sort: String): List<Long> {
            val body = mockMvc.perform(
                get("/api/tutorials")
                    .param("keyword", unique)
                    .param("sort", sort)
                    .param("page", "1")
                    .param("size", "20"),
            )
                .andExpect(status().isOk)
                .andReturn()
                .response
                .contentAsString
            return objectMapper.readTree(body)["data"]["items"].map { it["id"].asLong() }
        }

        val recommendedIds = homeIds("RECOMMENDED")
        val hotIds = homeIds("HOT")
        val latestIds = homeIds("LATEST")
        val latestExpectedId = baseRecommendedOrder.last().tutorialId

        assertThat(recommendedIds.take(seeds.size)).containsExactlyElementsOf(recommendedOrder.map { it.tutorialId })
        assertThat(hotIds.first()).isNotEqualTo(recommendedIds.first())
        assertThat(latestIds.first()).isEqualTo(latestExpectedId)
    }

    private fun createAndCompleteUpload(token: String, resourceType: String, ownerType: String, ownerId: Long, purpose: String, fileName: String, url: String, contentType: String): Long {
        val json = mockMvc.perform(
            post("/api/resources/upload-sessions")
                .header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"resourceType":"$resourceType","ownerType":"$ownerType","ownerId":$ownerId,"purpose":"$purpose","fileName":"$fileName","contentType":"$contentType","sha256":"$SHA"}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.url").value(url))
            .andReturn().response.contentAsString
        val data = objectMapper.readTree(json)["data"]
        val uploadSessionId = data["uploadSessionId"].asText()
        `when`(storageHeadClient.head(url)).thenReturn(StorageObjectHead(10, SHA, contentType))
        mockMvc.perform(post("/api/resources/upload-sessions/$uploadSessionId/complete").header("Authorization", token))
            .andExpect(status().isOk)
        return data["resourceId"].asLong()
    }

    private fun createProfileRecords(token: String, tutorialId: Long) {
        mockMvc.perform(post("/api/tutorials/$tutorialId/save").header("Authorization", token))
            .andExpect(status().isOk)
        mockMvc.perform(post("/api/tutorials/$tutorialId/like").header("Authorization", token))
            .andExpect(status().isOk)
        mockMvc.perform(
            patch("/api/tutorials/$tutorialId/progress")
                .header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"lastPositionMs":12000,"progressPercent":0.25,"currentStepIndex":1}"""),
        )
            .andExpect(status().isOk)
    }

    private fun assertProfileContains(token: String, tutorialId: Long, expectedTotal: Int) {
        mockMvc.perform(get("/api/profile/saves").header("Authorization", token))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.total").value(expectedTotal))
            .andExpect(jsonPath("$.data.items[?(@.tutorialId == $tutorialId)]").exists())
        mockMvc.perform(get("/api/profile/likes").header("Authorization", token))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.total").value(expectedTotal))
            .andExpect(jsonPath("$.data.items[?(@.tutorialId == $tutorialId)]").exists())
        mockMvc.perform(get("/api/profile/learning").header("Authorization", token))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.total").value(expectedTotal))
            .andExpect(jsonPath("$.data.items[?(@.tutorialId == $tutorialId)]").exists())
        mockMvc.perform(get("/api/profile").header("Authorization", token))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.stats.savedTutorialCount").value(expectedTotal))
            .andExpect(jsonPath("$.data.stats.likedTutorialCount").value(expectedTotal))
            .andExpect(jsonPath("$.data.stats.learningCount").value(expectedTotal))
    }

    private fun assertProfileDoesNotContain(token: String, tutorialId: Long, expectedTotal: Int) {
        mockMvc.perform(get("/api/profile/saves").header("Authorization", token))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.total").value(expectedTotal))
            .andExpect(jsonPath("$.data.items[?(@.tutorialId == $tutorialId)]").doesNotExist())
        mockMvc.perform(get("/api/profile/likes").header("Authorization", token))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.total").value(expectedTotal))
            .andExpect(jsonPath("$.data.items[?(@.tutorialId == $tutorialId)]").doesNotExist())
        mockMvc.perform(get("/api/profile/learning").header("Authorization", token))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.total").value(expectedTotal))
            .andExpect(jsonPath("$.data.items[?(@.tutorialId == $tutorialId)]").doesNotExist())
        mockMvc.perform(get("/api/profile").header("Authorization", token))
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

    private fun assertNonPublicInteractionsRejected(token: String, tutorialId: Long) {
        mockMvc.perform(post("/api/tutorials/$tutorialId/like").header("Authorization", token))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.NOT_FOUND))
        mockMvc.perform(post("/api/tutorials/$tutorialId/save").header("Authorization", token))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.NOT_FOUND))
        mockMvc.perform(
            patch("/api/tutorials/$tutorialId/progress")
                .header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"lastPositionMs":1,"progressPercent":0.5,"currentStepIndex":0}"""),
        )
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.NOT_FOUND))
        mockMvc.perform(get("/api/tutorials/$tutorialId/comments"))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.NOT_FOUND))
        val commentsBefore = contentJdbc.queryForObject("SELECT COUNT(1) FROM comments WHERE tutorial_id = ?", Long::class.java, tutorialId)
        mockMvc.perform(
            post("/api/tutorials/$tutorialId/comments")
                .header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"content":"should not create"}"""),
        )
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.NOT_FOUND))
        assertThat(contentJdbc.queryForObject("SELECT COUNT(1) FROM comments WHERE tutorial_id = ?", Long::class.java, tutorialId)).isEqualTo(commentsBefore)
    }

    private fun <T> withAuthoringUnlocked(seed: Seed, block: () -> T): T {
        unlockAuthoring(seed)
        return try {
            block()
        } finally {
            publishSeed(seed)
        }
    }

    private fun unlockAuthoring(seed: Seed) {
        contentJdbc.update(
            "UPDATE tutorials SET status = 'DRAFT', review_status = 'DRAFT', published_at = NULL WHERE id = ?",
            seed.tutorialId,
        )
    }

    private fun publishSeed(seed: Seed) {
        contentJdbc.update(
            "UPDATE tutorials SET status = 'PUBLISHED', review_status = 'APPROVED', published_at = CURRENT_TIMESTAMP WHERE id = ?",
            seed.tutorialId,
        )
        val videoId = tutorialsMapper.findById(seed.tutorialId)?.primaryVideoId
        if (videoId != null) {
            videosMapper.markReady(videoId, "/file/public/videos/$videoId/hls/master.m3u8", "/file/public/videos/$videoId/poster/cover.jpg", 28433, 1920, 1080, java.time.OffsetDateTime.now())
        }
    }

    private fun seedPublishedReadyTutorial(): Seed {
        val unique = System.nanoTime().toString()
        val author = authFactory.createUserWithPassword("p0_$unique", "P0 Author", "p0_$unique@test.com", "123456")
        val community = communityFactory.createCommunity("P0 $unique", "p0-$unique", author.id!!)
        return seedPublishedReadyTutorial(author, community.id!!, "P0 Tutorial $unique", "P0 Summary $unique")
    }

    private fun seedPublishedReadyTutorial(author: com.meow.auth.entity.User, communityId: Long, title: String, summary: String): Seed {
        val tutorial = Tutorials(communityId = communityId, authorUserId = author.id!!, title = title, summary = summary)
        tutorialsMapper.insert(tutorial)
        val video = Videos(tutorialId = tutorial.id!!, role = "PRIMARY", sortOrder = 0, playbackType = "HLS", status = "READY")
        videosMapper.insert(video)
        tutorialsMapper.updatePrimaryVideo(tutorial.id!!, video.id!!)
        videosMapper.markReady(video.id!!, "/file/public/videos/${video.id}/hls/master.m3u8", "/file/public/videos/${video.id}/poster/cover.jpg", 28433, 1920, 1080, java.time.OffsetDateTime.now())
        contentJdbc.update("UPDATE tutorials SET status = 'PUBLISHED', review_status = 'APPROVED', published_at = CURRENT_TIMESTAMP WHERE id = ?", tutorial.id)
        return Seed(author, tutorial.id!!, title, summary)
    }

    private fun bearer(user: com.meow.auth.entity.User): String = tokenHelper.bearer(tokenHelper.createAccessToken(user, 3600))

    private fun anyCredentialRequest(): IssueResourceCredentialRequest =
        any(IssueResourceCredentialRequest::class.java)
            ?: IssueResourceCredentialRequest("oss:PutObject", "public", "dummy", "1", "upload_tutorial_source")

    private data class Seed(val author: com.meow.auth.entity.User, val tutorialId: Long, val title: String, val summary: String)

    private companion object {
        const val SHA = "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb"
    }
}
