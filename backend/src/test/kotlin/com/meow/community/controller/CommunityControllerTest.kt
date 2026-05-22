package com.meow.community.controller

import com.meow.auth.fixture.AuthTestDataFactory
import com.meow.common.support.JsonTestUtil
import com.meow.common.support.TestTokenHelper
import com.meow.common.util.TestSql
import com.meow.community.fixture.CommunityTestDataFactory
import com.meow.security.jwt.JwtTokenProvider
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.MediaType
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

    @Test
    fun shouldCreateListDetailAndFollowFlow() {
        val creator = authTestDataFactory.createUserWithPassword("creator_3", "Creator Three", "creator3@test.com", "123456")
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

        val communityId = jsonTestUtil.readTree(createResult.response.contentAsString).path("data").path("communityId").asLong()

        mockMvc.perform(get("/api/communities"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.items[0].creator.username").value("creator_3"))

        mockMvc.perform(get("/api/communities/$communityId"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.communityId").value(communityId.toInt()))

        mockMvc.perform(post("/api/communities/$communityId/follow").header("Authorization", testTokenHelper.bearer(followerToken)))
            .andExpect(status().isOk)

        mockMvc.perform(post("/api/communities/$communityId/follow").header("Authorization", testTokenHelper.bearer(followerToken)))
            .andExpect(status().isOk)

        mockMvc.perform(delete("/api/communities/$communityId/follow").header("Authorization", testTokenHelper.bearer(followerToken)))
            .andExpect(status().isOk)

        mockMvc.perform(delete("/api/communities/$communityId/follow").header("Authorization", testTokenHelper.bearer(followerToken)))
            .andExpect(status().isOk)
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
}
