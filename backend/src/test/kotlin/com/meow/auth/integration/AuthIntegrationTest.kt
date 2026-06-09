package com.meow.auth.integration

import com.meow.auth.fixture.AuthTestDataFactory
import com.meow.common.exception.ApiErrorCodes
import com.meow.common.support.JsonTestUtil
import com.meow.common.support.TestTokenHelper
import com.meow.common.util.TestSql
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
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
@Sql(scripts = [TestSql.IDENTITY_SCHEMA, TestSql.IDENTITY_CLEANUP], executionPhase = ExecutionPhase.BEFORE_TEST_METHOD)
@Sql(scripts = [TestSql.IDENTITY_CLEANUP], executionPhase = ExecutionPhase.AFTER_TEST_METHOD)
class AuthIntegrationTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var jsonTestUtil: JsonTestUtil

    @Autowired
    private lateinit var authTestDataFactory: AuthTestDataFactory

    @Autowired
    private lateinit var testTokenHelper: TestTokenHelper

    @Test
    fun shouldCompleteAuthenticationFlowFromRegisterToMe() {
        mockMvc.perform(
            post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    jsonTestUtil.toJson(
                        authTestDataFactory.registerRequest("flow_user", "Flow User", "flow_user@example.com", "abc123"),
                    ),
                ),
        ).andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(0))

        val loginResult = mockMvc.perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    jsonTestUtil.toJson(
                        authTestDataFactory.loginRequest("flow_user", "abc123"),
                    ),
                ),
        ).andExpect(status().isOk)
            .andExpect(jsonPath("$.data.accessToken").isNotEmpty)
            .andExpect(jsonPath("$.data.refreshToken").isNotEmpty)
            .andReturn()

        val loginJson = jsonTestUtil.readTree(loginResult.response.contentAsString)
        val accessToken = loginJson.path("data").path("accessToken").asText()

        mockMvc.perform(
            get("/api/users/me")
                .header("Authorization", testTokenHelper.bearer(accessToken)),
        ).andExpect(status().isOk)
            .andExpect(jsonPath("$.data.username").value("flow_user"))
    }

    @Test
    fun shouldValidateRegisterPasswordComplexity() {
        listOf("123456", "abcdef").forEachIndexed { index, password ->
            mockMvc.perform(
                post("/api/auth/register")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        jsonTestUtil.toJson(
                            authTestDataFactory.registerRequest(
                                "weak_user_$index",
                                "Weak User",
                                "weak_user_$index@example.com",
                                password,
                            ),
                        ),
                    ),
            ).andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.code").value(ApiErrorCodes.PARAM_INVALID))
                .andExpect(jsonPath("$.message").value("密码需包含数字、字母、特殊字符中的至少两类"))
        }

        listOf("abc123", "abc@12", "123@45").forEachIndexed { index, password ->
            mockMvc.perform(
                post("/api/auth/register")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        jsonTestUtil.toJson(
                            authTestDataFactory.registerRequest(
                                "strong_user_$index",
                                "strong_user_$index",
                                "strong_user_$index@example.com",
                                password,
                            ),
                        ),
                    ),
            ).andExpect(status().isOk)
                .andExpect(jsonPath("$.code").value(0))
        }
    }

    @Test
    fun duplicateUserChecksAndLoginRemainUnchanged() {
        mockMvc.perform(
            post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonTestUtil.toJson(authTestDataFactory.registerRequest("dup_user", "dup_user", "dup_user@example.com", "abc123"))),
        ).andExpect(status().isOk)

        mockMvc.perform(
            post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonTestUtil.toJson(authTestDataFactory.registerRequest("dup_user", "Dup Other", "dup_other@example.com", "abc123"))),
        ).andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.USERNAME_ALREADY_EXISTS))

        mockMvc.perform(
            post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonTestUtil.toJson(authTestDataFactory.registerRequest("dup_other", "Dup Other", "dup_user@example.com", "abc123"))),
        ).andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.EMAIL_ALREADY_EXISTS))

        mockMvc.perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonTestUtil.toJson(authTestDataFactory.loginRequest("dup_user", "abc123"))),
        ).andExpect(status().isOk)
            .andExpect(jsonPath("$.data.accessToken").isNotEmpty)
    }
}
