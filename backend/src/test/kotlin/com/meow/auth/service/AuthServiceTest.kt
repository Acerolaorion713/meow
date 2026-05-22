package com.meow.auth.service

import com.meow.auth.dto.request.LoginRequest
import com.meow.auth.dto.request.RefreshTokenRequest
import com.meow.auth.dto.request.RegisterRequest
import com.meow.auth.fixture.AuthTestDataFactory
import com.meow.auth.mapper.AuthMapper
import com.meow.auth.mapper.SessionMapper
import com.meow.auth.mapper.UserMapper
import com.meow.common.exception.BusinessException
import com.meow.common.exception.ErrorCode
import com.meow.common.fixture.TestUserFixture
import com.meow.common.support.TestTokenHelper
import com.meow.common.util.PasswordUtil
import com.meow.common.util.TestSql
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.jdbc.Sql
import org.springframework.test.context.jdbc.Sql.ExecutionPhase
import java.time.LocalDateTime
import java.util.UUID

@SpringBootTest
@ActiveProfiles("test")
@Sql(scripts = [TestSql.IDENTITY_SCHEMA, TestSql.CONTENT_SCHEMA, TestSql.RECORD_SCHEMA, TestSql.IDENTITY_CLEANUP, TestSql.CONTENT_CLEANUP, TestSql.RECORD_CLEANUP], executionPhase = ExecutionPhase.BEFORE_TEST_METHOD)
@Sql(scripts = [TestSql.RECORD_CLEANUP, TestSql.CONTENT_CLEANUP, TestSql.IDENTITY_CLEANUP], executionPhase = ExecutionPhase.AFTER_TEST_METHOD)
class AuthServiceTest {

    @Autowired
    private lateinit var authService: AuthService

    @Autowired
    private lateinit var userMapper: UserMapper

    @Autowired
    private lateinit var authMapper: AuthMapper

    @Autowired
    private lateinit var sessionMapper: SessionMapper

    @Autowired
    private lateinit var passwordUtil: PasswordUtil

    @Autowired
    private lateinit var authTestDataFactory: AuthTestDataFactory

    @Autowired
    private lateinit var testTokenHelper: TestTokenHelper

    @Test
    fun shouldRegisterAndPersistUserAndAuth() {
        authService.register(
            RegisterRequest(
                username = "service_user",
                nickname = "Service User",
                email = "service_user@example.com",
                password = TestUserFixture.DEFAULT_PASSWORD,
            ),
        )

        val user = userMapper.findByUsername("service_user")
        assertThat(user).isNotNull
        val auth = authMapper.findByUserId(user!!.id!!)
        assertThat(auth).isNotNull
        assertThat(passwordUtil.matches(TestUserFixture.DEFAULT_PASSWORD, auth!!.passwordHash)).isTrue()
    }

    @Test
    fun shouldRejectRegisterWhenUsernameExists() {
        authTestDataFactory.createDefaultAuthDataset()

        assertThatThrownBy {
            authService.register(
                RegisterRequest(
                    username = TestUserFixture.ACTIVE_USERNAME,
                    nickname = "Duplicated",
                    email = "another@example.com",
                    password = TestUserFixture.DEFAULT_PASSWORD,
                ),
            )
        }.isInstanceOf(BusinessException::class.java)
            .hasMessage(ErrorCode.USERNAME_ALREADY_EXISTS.message)
    }

    @Test
    fun shouldLoginAndCreateSessionWhenAccountIsUsername() {
        authTestDataFactory.createDefaultAuthDataset()
        val response = authService.login(LoginRequest(TestUserFixture.ACTIVE_USERNAME, TestUserFixture.DEFAULT_PASSWORD))

        assertThat(response.accessToken).isNotBlank()
        assertThat(response.refreshToken).isNotBlank()
        assertThat(sessionMapper.countAll()).isEqualTo(1)

        val user = userMapper.findByUsername(TestUserFixture.ACTIVE_USERNAME)!!
        val auth = authMapper.findByUserId(user.id!!)
        assertThat(auth?.lastLoginAt).isNotNull
        assertThat(auth?.loginFailCount).isEqualTo(0)
    }

    @Test
    fun shouldIncreaseLoginFailCountWhenPasswordIsWrong() {
        authTestDataFactory.createDefaultAuthDataset()

        assertThatThrownBy {
            authService.login(LoginRequest(TestUserFixture.ACTIVE_USERNAME, "wrong-password"))
        }.isInstanceOf(BusinessException::class.java)
            .hasMessage(ErrorCode.ACCOUNT_OR_PASSWORD_ERROR.message)

        val user = userMapper.findByUsername(TestUserFixture.ACTIVE_USERNAME)!!
        val auth = authMapper.findByUserId(user.id!!)
        assertThat(auth?.loginFailCount).isEqualTo(1)
    }

    @Test
    fun shouldRefreshAccessTokenAndUpdateSessionLastUsedAt() {
        authTestDataFactory.createDefaultAuthDataset()
        val login = authService.login(LoginRequest(TestUserFixture.ACTIVE_USERNAME, TestUserFixture.DEFAULT_PASSWORD))

        val refresh = authService.refreshToken(RefreshTokenRequest(login.refreshToken))

        assertThat(refresh.accessToken).isNotBlank()
        val session = sessionMapper.findByRefreshTokenHash(com.meow.common.util.TokenHashUtil.sha256(login.refreshToken))
        assertThat(session?.lastUsedAt).isNotNull
    }

    @Test
    fun shouldFailRefreshWhenSessionIsRevoked() {
        val user = authTestDataFactory.createUserWithPassword(
            username = "revoked_user",
            nickname = "Revoked User",
            email = "revoked_user@example.com",
            password = TestUserFixture.DEFAULT_PASSWORD,
        )
        val jti = UUID.randomUUID()
        val refreshToken = testTokenHelper.createRefreshToken(user, jti, 600)
        authTestDataFactory.createSession(user.id!!, refreshToken, jti, LocalDateTime.now().plusMinutes(5), true)

        assertThatThrownBy {
            authService.refreshToken(RefreshTokenRequest(refreshToken))
        }.isInstanceOf(BusinessException::class.java)
            .hasMessage(ErrorCode.SESSION_INVALID.message)
    }
}
