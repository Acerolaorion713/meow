package com.meow.auth.controller

import com.meow.auth.fixture.AuthTestDataFactory
import com.meow.common.exception.ErrorCode
import com.meow.common.support.TestTokenHelper
import com.meow.common.util.TestSql
import com.meow.security.jwt.JwtTokenProvider
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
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
@Sql(scripts = [TestSql.IDENTITY_SCHEMA, TestSql.CONTENT_SCHEMA, TestSql.RECORD_SCHEMA, TestSql.IDENTITY_CLEANUP, TestSql.CONTENT_CLEANUP, TestSql.RECORD_CLEANUP], executionPhase = ExecutionPhase.BEFORE_TEST_METHOD)
@Sql(scripts = [TestSql.RECORD_CLEANUP, TestSql.CONTENT_CLEANUP, TestSql.IDENTITY_CLEANUP], executionPhase = ExecutionPhase.AFTER_TEST_METHOD)
class UserControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var jwtTokenProvider: JwtTokenProvider

    @Autowired
    private lateinit var testTokenHelper: TestTokenHelper

    @Autowired
    private lateinit var authTestDataFactory: AuthTestDataFactory

    @Test
    fun shouldReturnCurrentUserInfoWhenAccessTokenIsValid() {
        val user = authTestDataFactory.createUserWithPassword(
            username = "active_user",
            nickname = "Active User",
            email = "active_user@example.com",
            password = "123456",
        )
        val accessToken = jwtTokenProvider.generateAccessToken(user)

        mockMvc.perform(
            get("/api/users/me")
                .header("Authorization", testTokenHelper.bearer(accessToken)),
        ).andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(0))
            .andExpect(jsonPath("$.data.username").value("active_user"))
            .andExpect(jsonPath("$.data.email").value("active_user@example.com"))
    }

    @Test
    fun shouldReturnUnauthorizedWhenTokenMissing() {
        mockMvc.perform(get("/api/users/me"))
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value(ErrorCode.UNAUTHORIZED.code))
    }

    @Test
    fun shouldReturnUnauthorizedWhenAccessTokenInvalid() {
        mockMvc.perform(
            get("/api/users/me")
                .header("Authorization", testTokenHelper.bearer("invalid-token")),
        ).andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value(ErrorCode.UNAUTHORIZED.code))
    }
}
