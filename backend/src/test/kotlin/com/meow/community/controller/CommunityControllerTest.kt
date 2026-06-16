package com.meow.community.controller

import com.meow.auth.enums.UserRole
import com.meow.auth.fixture.AuthTestDataFactory
import com.meow.common.exception.ApiErrorCodes
import com.meow.common.support.JsonTestUtil
import com.meow.common.support.TestTokenHelper
import com.meow.common.util.TestSql
import com.meow.community.fixture.CommunityTestDataFactory
import com.meow.security.jwt.JwtTokenProvider
import org.junit.jupiter.api.Test
import org.hamcrest.Matchers.greaterThanOrEqualTo
import org.hamcrest.Matchers.hasItem
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.jdbc.Sql
import org.springframework.test.context.jdbc.Sql.ExecutionPhase
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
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
class CommunityControllerTest {
    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var authTestDataFactory: AuthTestDataFactory

    @Autowired
    private lateinit var communityTestDataFactory: CommunityTestDataFactory

    @Autowired
    private lateinit var jwtTokenProvider: JwtTokenProvider

    @Autowired
    private lateinit var testTokenHelper: TestTokenHelper

    @Autowired
    private lateinit var jsonTestUtil: JsonTestUtil

    @Autowired
    @Qualifier("contentJdbcTemplate")
    private lateinit var contentJdbcTemplate: JdbcTemplate

    @Test
    fun shouldCreateListDetailAndFollowFlow() {
        val creator = authTestDataFactory.createUserWithPassword(
            "creator_3",
            "Creator Three",
            "creator3@test.com",
            "123456",
            role = UserRole.CREATOR.name,
        )
        val follower = authTestDataFactory.createUserWithPassword("follower_3", "Follower Three", "follower3@test.com", "123456")
        val creatorToken = jwtTokenProvider.generateAccessToken(creator)
        val followerToken = jwtTokenProvider.generateAccessToken(follower)

        val createBody = mapOf("name" to "Community C", "slug" to "community-c", "description" to "desc")
        val createResult = mockMvc.perform(
            post("/api/communities")
                .header("Authorization", testTokenHelper.bearer(creatorToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonTestUtil.toJson(createBody)),
        ).andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(0))
            .andReturn()

        val communityId = jsonTestUtil.readTree(createResult.response.contentAsString).path("data").path("id").asLong()
        contentJdbcTemplate.update(
            """
            INSERT INTO tutorials (community_id, author_user_id, title, summary, status, review_status, published_at)
            VALUES (?, ?, ?, ?, 'PUBLISHED', 'APPROVED', NULL)
            """.trimIndent(),
            communityId,
            creator.id,
            "Published Without Timestamp",
            "regression fixture",
        )

        mockMvc.perform(get("/api/communities").param("size", "100"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.total").value(greaterThanOrEqualTo(1)))
            .andExpect(jsonPath("$.data.items[*].id").value(hasItem(communityId.toInt())))

        mockMvc.perform(get("/api/communities/$communityId"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.id").value(communityId.toInt()))

        mockMvc.perform(post("/api/communities/$communityId/follow").header("Authorization", testTokenHelper.bearer(followerToken)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.followed").value(true))

        mockMvc.perform(post("/api/communities/$communityId/follow").header("Authorization", testTokenHelper.bearer(followerToken)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.followed").value(true))

        mockMvc.perform(delete("/api/communities/$communityId/follow").header("Authorization", testTokenHelper.bearer(followerToken)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.followed").value(false))

        mockMvc.perform(delete("/api/communities/$communityId/follow").header("Authorization", testTokenHelper.bearer(followerToken)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.followed").value(false))
    }

    @Test
    fun shouldListFollowerCount() {
        val creator = authTestDataFactory.createUserWithPassword("creator_4", "Creator Four", "creator4@test.com", "123456")
        val follower = authTestDataFactory.createUserWithPassword("follower_4", "Follower Four", "follower4@test.com", "123456")
        val community = communityTestDataFactory.createCommunity("Community D", "community-d", creator.id!!)
        communityTestDataFactory.follow(community.id!!, follower.id!!)

        mockMvc.perform(get("/api/communities"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.items[0].followerCount").value(1))
    }

    @Test
    fun shouldReturnCommunityContractErrors() {
        val user = authTestDataFactory.createUserWithPassword("community_user", "Community User", "community_user@test.com", "123456")
        val userToken = jwtTokenProvider.generateAccessToken(user)

        mockMvc.perform(get("/api/communities").param("view", "FOLLOWED"))
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.ACCESS_TOKEN_MISSING))

        mockMvc.perform(get("/api/communities").param("view", "NOPE"))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.PARAM_INVALID))

        mockMvc.perform(
            post("/api/communities")
                .header("Authorization", testTokenHelper.bearer(userToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonTestUtil.toJson(mapOf("name" to "Nope", "slug" to "nope", "description" to "desc"))),
        ).andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.FORBIDDEN))

        val archived = communityTestDataFactory.createCommunity("Community Archived", "community-archived", user.id!!, status = "ARCHIVED")
        mockMvc.perform(get("/api/communities/${archived.id}"))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.NOT_FOUND))
    }

    @Test
    fun shouldValidateCommunitySlugMessages() {
        val creator = authTestDataFactory.createUserWithPassword(
            "slug_creator",
            "Slug Creator",
            "slug_creator@test.com",
            "123456",
            role = UserRole.CREATOR.name,
        )
        val token = testTokenHelper.bearer(jwtTokenProvider.generateAccessToken(creator))

        fun create(name: String, slug: String) =
            post("/api/communities")
                .header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonTestUtil.toJson(mapOf("name" to name, "slug" to slug, "description" to "desc")))

        mockMvc.perform(create("Frontend", "frontend"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(0))

        mockMvc.perform(create("Frontend Dev", "frontend-dev"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(0))

        listOf("中文", "Frontend", "front_end", "front end", "front--end", "-frontend", "frontend-").forEachIndexed { index, slug ->
            mockMvc.perform(create("Bad Slug $index", slug))
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.code").value(ApiErrorCodes.PARAM_INVALID))
                .andExpect(jsonPath("$.message").value("Slug 只能包含小写字母、数字和短横线，且不能以短横线开头或结尾"))
        }

        listOf("overview", "search", "me").forEachIndexed { index, slug ->
            mockMvc.perform(create("Reserved Slug $index", slug))
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.code").value(ApiErrorCodes.PARAM_INVALID))
                .andExpect(jsonPath("$.message").value("该 Slug 为系统保留字段，请更换"))
        }

        mockMvc.perform(create("Numeric Slug", "123"))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.PARAM_INVALID))

        mockMvc.perform(create("Frontend", "frontend-copy"))
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.COMMUNITY_NAME_EXISTS))

        mockMvc.perform(create("Frontend Copy", "frontend"))
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.COMMUNITY_SLUG_EXISTS))
    }

    @Test
    fun shouldReturnOverviewAndCommunityTutorials() {
        val author = authTestDataFactory.createUserWithPassword("community_author", "Community Author", "community_author@test.com", "123456")
        val community = communityTestDataFactory.createCommunity("Community Feed", "community-feed", author.id!!)
        contentJdbcTemplate.update(
            """
            INSERT INTO tutorials (community_id, author_user_id, title, summary, status, review_status, published_at)
            VALUES (?, ?, ?, ?, 'PUBLISHED', 'APPROVED', CURRENT_TIMESTAMP)
            """.trimIndent(),
            community.id,
            author.id,
            "Feed Tutorial",
            "Feed summary",
        )
        val tutorialId = contentJdbcTemplate.queryForObject(
            "SELECT id FROM tutorials WHERE title = ?",
            Long::class.java,
            "Feed Tutorial",
        )!!
        contentJdbcTemplate.update(
            """
            INSERT INTO videos (tutorial_id, role, sort_order, playback_url, playback_type, duration_ms, status)
            VALUES (?, 'PRIMARY', 0, ?, 'HLS', NULL, 'READY')
            """.trimIndent(),
            tutorialId,
            "/file/public/videos/$tutorialId/hls/master.m3u8",
        )
        val videoId = contentJdbcTemplate.queryForObject(
            "SELECT id FROM videos WHERE tutorial_id = ? AND role = 'PRIMARY'",
            Long::class.java,
            tutorialId,
        )!!
        contentJdbcTemplate.update("UPDATE tutorials SET primary_video_id = ? WHERE id = ?", videoId, tutorialId)

        mockMvc.perform(get("/api/communities/overview"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.communityCount").value(greaterThanOrEqualTo(1)))
            .andExpect(jsonPath("$.data.tutorialCount").value(greaterThanOrEqualTo(1)))
            .andExpect(jsonPath("$.data.followCount").value(greaterThanOrEqualTo(0)))

        mockMvc.perform(get("/api/communities/community-feed/tutorials"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.items[0].title").value("Feed Tutorial"))
            .andExpect(jsonPath("$.data.items[0].author.nickname").value("Community Author"))
            .andExpect(jsonPath("$.data.items[0].community.slug").value("community-feed"))
            .andExpect(jsonPath("$.data.hasNext").value(false))
    }
}
