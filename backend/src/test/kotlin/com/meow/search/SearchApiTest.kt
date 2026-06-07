package com.meow.search

import com.meow.auth.fixture.AuthTestDataFactory
import com.meow.common.exception.ApiErrorCodes
import com.meow.common.support.TestTokenHelper
import com.meow.common.util.TestSql
import com.meow.community.fixture.CommunityTestDataFactory
import com.meow.content.entity.Tutorials
import com.meow.content.entity.Videos
import com.meow.gateway.internal.mapper.content.TutorialsMapper
import com.meow.gateway.internal.mapper.content.VideosMapper
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.jdbc.Sql
import org.springframework.test.context.jdbc.Sql.ExecutionPhase
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Sql(
    scripts = [TestSql.IDENTITY_SCHEMA, TestSql.CONTENT_SCHEMA, TestSql.RECORD_SCHEMA, TestSql.IDENTITY_CLEANUP, TestSql.CONTENT_CLEANUP, TestSql.RECORD_CLEANUP],
    executionPhase = ExecutionPhase.BEFORE_TEST_METHOD,
)
@Sql(scripts = [TestSql.IDENTITY_CLEANUP, TestSql.CONTENT_CLEANUP, TestSql.RECORD_CLEANUP], executionPhase = ExecutionPhase.AFTER_TEST_METHOD)
class SearchApiTest {
    @Autowired private lateinit var mockMvc: MockMvc
    @Autowired private lateinit var authFactory: AuthTestDataFactory
    @Autowired private lateinit var communityFactory: CommunityTestDataFactory
    @Autowired private lateinit var tutorialsMapper: TutorialsMapper
    @Autowired private lateinit var videosMapper: VideosMapper
    @Autowired private lateinit var tokenHelper: TestTokenHelper
    @Autowired @Qualifier("recordJdbcTemplate") private lateinit var recordJdbc: JdbcTemplate
    @Autowired @Qualifier("contentJdbcTemplate") private lateinit var contentJdbc: JdbcTemplate
    @Autowired @Qualifier("identityJdbcTemplate") private lateinit var identityJdbc: JdbcTemplate

    @Test
    fun validatesSearchParameters() {
        mockMvc.perform(get("/api/search"))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.PARAM_MISSING))
        mockMvc.perform(get("/api/search").param("q", " "))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.PARAM_INVALID))
        mockMvc.perform(get("/api/search").param("q", "x".repeat(101)))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.PARAM_INVALID))
        mockMvc.perform(get("/api/search").param("q", "kotlin").param("type", "BAD"))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.PARAM_INVALID))
        mockMvc.perform(get("/api/search").param("q", "kotlin").param("sort", "BAD"))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.PARAM_INVALID))
        mockMvc.perform(get("/api/search").param("q", "kotlin").param("page", "0"))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.PARAM_INVALID))
        mockMvc.perform(get("/api/search").param("q", "kotlin").param("size", "51"))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.PARAM_INVALID))
    }

    @Test
    fun searchesTutorialUserCommunityAndViewerState() {
        val author = authFactory.createUserWithPassword("search_author", "Needle Mentor", "search_author@test.com", "123456")
        val viewer = authFactory.createUserWithPassword("search_viewer", "Search Viewer", "search_viewer@test.com", "123456")
        val community = communityFactory.createCommunity("Needle Community", "needle-community", author.id!!)
        val tutorial = seedTutorial(author.id!!, community.id!!, "Needle Kotlin", "Learn search APIs")
        seedTutorial(author.id!!, community.id!!, "Author Draft Tutorial", "not counted", status = "DRAFT", reviewStatus = "DRAFT")
        seedTutorial(author.id!!, community.id!!, "Author Processing Tutorial", "not counted", videoStatus = "PROCESSING")
        communityFactory.follow(community.id!!, viewer.id!!)
        recordJdbc.update("INSERT INTO user_follows (follower_user_id, target_user_id) VALUES (?, ?)", viewer.id, author.id)
        recordJdbc.update("INSERT INTO likes (user_id, tutorial_id) VALUES (?, ?)", viewer.id, tutorial)
        recordJdbc.update("INSERT INTO saves (user_id, tutorial_id) VALUES (?, ?)", viewer.id, tutorial)
        contentJdbc.update("INSERT INTO comments (tutorial_id, author_user_id, content, status) VALUES (?, ?, 'nice', 'NORMAL')", tutorial, viewer.id)

        val token = tokenHelper.bearer(tokenHelper.createAccessToken(viewer, 3600))
        mockMvc.perform(get("/api/search").header("Authorization", token).param("q", "Needle").param("type", "ALL").param("sort", "RELEVANCE"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.counts").doesNotExist())
            .andExpect(jsonPath("$.data.total").value(3))
        mockMvc.perform(get("/api/search").header("Authorization", token).param("q", "Needle Kotlin").param("type", "TUTORIAL"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.items[0].tutorial.id").value(tutorial))
            .andExpect(jsonPath("$.data.items[0].matchedFields[0]").value("TITLE"))
            .andExpect(jsonPath("$.data.items[0].tutorial.stats.viewCount").doesNotExist())
            .andExpect(jsonPath("$.data.items[0].tutorial.stats.likeCount").value(1))
            .andExpect(jsonPath("$.data.items[0].tutorial.viewerState.liked").value(true))
        mockMvc.perform(get("/api/search").header("Authorization", token).param("q", "search_author").param("type", "USER"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.items[0].matchedFields[0]").value("USERNAME"))
            .andExpect(jsonPath("$.data.items[0].user.stats.publishedTutorialCount").value(1))
            .andExpect(jsonPath("$.data.items[0].user.stats.followerCount").value(1))
            .andExpect(jsonPath("$.data.items[0].user.followerCount").doesNotExist())
            .andExpect(jsonPath("$.data.items[0].user.viewerState.followed").value(true))
            .andExpect(jsonPath("$.data.items[0].user.viewerState.self").value(false))
        mockMvc.perform(get("/api/search").header("Authorization", token).param("q", "needle-community").param("type", "COMMUNITY"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.items[0].matchedFields[0]").value("COMMUNITY_SLUG"))
            .andExpect(jsonPath("$.data.items[0].community.status").doesNotExist())
            .andExpect(jsonPath("$.data.items[0].community.stats.tutorialCount").value(2))
            .andExpect(jsonPath("$.data.items[0].community.stats.followerCount").value(1))
            .andExpect(jsonPath("$.data.items[0].community.followed").value(true))

        mockMvc.perform(get("/api/search").param("q", "Needle").param("type", "TUTORIAL"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.items[0].type").value("TUTORIAL"))
            .andExpect(jsonPath("$.data.items[0].tutorial.viewerState").doesNotExist())
    }

    @Test
    fun filtersInvisibleSearchTargets() {
        val author = authFactory.createUserWithPassword("hidden_author", "Hidden Author", "hidden_author@test.com", "123456")
        val community = communityFactory.createCommunity("Visible Community", "visible-community", author.id!!)
        val archivedCommunity = communityFactory.createCommunity("Archived Hidden", "archived-hidden", author.id!!, "ARCHIVED")
        seedTutorial(author.id!!, community.id!!, "Visible Needle", "ok")
        seedTutorial(author.id!!, community.id!!, "Draft Needle", "no", status = "DRAFT", reviewStatus = "DRAFT")
        seedTutorial(author.id!!, community.id!!, "Pending Needle", "no", status = "DRAFT", reviewStatus = "PENDING_REVIEW")
        seedTutorial(author.id!!, community.id!!, "Not Ready Needle", "no", videoStatus = "PROCESSING")
        seedTutorial(author.id!!, archivedCommunity.id!!, "Archived Needle", "no")
        val disabled = authFactory.createUserWithPassword("needle_disabled", "Needle Disabled", "needle_disabled@test.com", "123456")
        identityJdbc.update("UPDATE users SET status = 'DISABLED' WHERE id = ?", disabled.id)

        mockMvc.perform(get("/api/search").param("q", "Visible Needle").param("type", "TUTORIAL"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.total").value(1))
            .andExpect(jsonPath("$.data.items[0].tutorial.title").value("Visible Needle"))
        mockMvc.perform(get("/api/search").param("q", "Draft Needle").param("type", "TUTORIAL"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.total").value(0))
        mockMvc.perform(get("/api/search").param("q", "Pending Needle").param("type", "TUTORIAL"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.total").value(0))
        mockMvc.perform(get("/api/search").param("q", "Not Ready Needle").param("type", "TUTORIAL"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.total").value(0))
        mockMvc.perform(get("/api/search").param("q", "needle_disabled").param("type", "USER"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.total").value(0))
        mockMvc.perform(get("/api/search").param("q", "Archived").param("type", "COMMUNITY"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.total").value(0))
    }

    private fun seedTutorial(
        authorUserId: Long,
        communityId: Long,
        title: String,
        summary: String,
        status: String = "PUBLISHED",
        reviewStatus: String = "APPROVED",
        videoStatus: String = "READY",
    ): Long {
        val tutorial = Tutorials(communityId = communityId, authorUserId = authorUserId, title = title, summary = summary)
        tutorialsMapper.insert(tutorial)
        val video = Videos(tutorialId = tutorial.id!!, role = "PRIMARY", sortOrder = 0, playbackType = "HLS", status = videoStatus)
        videosMapper.insert(video)
        tutorialsMapper.updatePrimaryVideo(tutorial.id!!, video.id!!)
        if (videoStatus == "READY") {
            videosMapper.markReady(video.id!!, "/file/public/videos/${video.id}/hls/master.m3u8", "/file/public/videos/${video.id}/poster/cover.jpg", 28433, 1920, 1080, java.time.OffsetDateTime.now())
        }
        contentJdbc.update("UPDATE tutorials SET status = ?, review_status = ?, published_at = CURRENT_TIMESTAMP WHERE id = ?", status, reviewStatus, tutorial.id)
        return tutorial.id!!
    }
}
