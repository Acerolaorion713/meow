package com.meow.auth.controller

import com.meow.auth.fixture.AuthTestDataFactory
import com.meow.auth.mapper.SessionMapper
import com.meow.common.exception.ErrorCode
import com.meow.common.fixture.TestUserFixture
import com.meow.common.support.JsonTestUtil
import com.meow.common.util.TestSql
import org.assertj.core.api.Assertions.assertThat
import org.hamcrest.Matchers.containsString
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.MediaType
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.jdbc.Sql
import org.springframework.test.context.jdbc.Sql.ExecutionPhase
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Sql(scripts = [TestSql.IDENTITY_SCHEMA, TestSql.CONTENT_SCHEMA, TestSql.RECORD_SCHEMA, TestSql.IDENTITY_CLEANUP, TestSql.CONTENT_CLEANUP, TestSql.RECORD_CLEANUP], executionPhase = ExecutionPhase.BEFORE_TEST_METHOD)
@Sql(scripts = [TestSql.RECORD_CLEANUP, TestSql.CONTENT_CLEANUP, TestSql.IDENTITY_CLEANUP], executionPhase = ExecutionPhase.AFTER_TEST_METHOD)
class AuthControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var jsonTestUtil: JsonTestUtil

    @Autowired
    private lateinit var authTestDataFactory: AuthTestDataFactory

    @Autowired
    private lateinit var sessionMapper: SessionMapper

    @Test
    fun shouldRegisterSuccessfullyWhenRequestIsValid() {
        mockMvc.perform(
            post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    jsonTestUtil.toJson(
                        authTestDataFactory.registerRequest(
                            username = "new_user",
                            nickname = "New User",
                            email = "new_user@example.com",
                            password = TestUserFixture.DEFAULT_PASSWORD,
                        ),
                    ),
                ),
        ).andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(0))
    }

    @Test
    fun shouldFailRegisterWhenUsernameAlreadyExists() {
        authTestDataFactory.createDefaultAuthDataset()

        mockMvc.perform(
            post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    jsonTestUtil.toJson(
                        authTestDataFactory.registerRequest(
                            username = TestUserFixture.ACTIVE_USERNAME,
                            nickname = "Another User",
                            email = "another@example.com",
                            password = TestUserFixture.DEFAULT_PASSWORD,
                        ),
                    ),
                ),
        ).andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ErrorCode.USERNAME_ALREADY_EXISTS.code))
    }

    @Test
    fun shouldLoginSuccessfullyByUsername() {
        authTestDataFactory.createDefaultAuthDataset()

        mockMvc.perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    jsonTestUtil.toJson(
                        authTestDataFactory.loginRequest(
                            account = TestUserFixture.ACTIVE_USERNAME,
                            password = TestUserFixture.DEFAULT_PASSWORD,
                        ),
                    ),
                ),
        ).andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(0))
            .andExpect(jsonPath("$.data.accessToken").isNotEmpty)
            .andExpect(jsonPath("$.data.refreshToken").isNotEmpty)

        assertThat(sessionMapper.countAll()).isEqualTo(1)
    }

    @Test
    fun shouldFailRegisterWhenEmailFormatInvalid() {
        mockMvc.perform(
            post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    jsonTestUtil.toJson(
                        authTestDataFactory.registerRequest(
                            username = "new_user",
                            nickname = "New User",
                            email = "invalid-email",
                            password = TestUserFixture.DEFAULT_PASSWORD,
                        ),
                    ),
                ),
        ).andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ErrorCode.BAD_REQUEST.code))
            .andExpect(jsonPath("$.message").value(containsString("email")))
    }
}
