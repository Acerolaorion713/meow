package com.meow.bootstrap

import com.meow.auth.dto.request.LoginRequest
import com.meow.auth.dto.request.RefreshTokenRequest
import com.meow.auth.enums.UserRole
import com.meow.auth.enums.UserStatus
import com.meow.auth.fixture.AuthTestDataFactory
import com.meow.auth.service.AuthService
import com.meow.common.util.PasswordUtil
import com.meow.common.util.TestSql
import com.meow.gateway.internal.mapper.identity.AuthMapper
import com.meow.gateway.internal.mapper.identity.UserMapper
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.jdbc.Sql
import org.springframework.test.context.jdbc.Sql.ExecutionPhase
import java.time.LocalDateTime

@SpringBootTest
@ActiveProfiles("test")
@Sql(scripts = [TestSql.IDENTITY_SCHEMA, TestSql.IDENTITY_CLEANUP], executionPhase = ExecutionPhase.BEFORE_TEST_METHOD)
@Sql(scripts = [TestSql.IDENTITY_CLEANUP], executionPhase = ExecutionPhase.AFTER_TEST_METHOD)
class AdminBootstrapServiceTest {
    @Autowired private lateinit var properties: AdminBootstrapProperties
    @Autowired private lateinit var service: AdminBootstrapService
    @Autowired private lateinit var authService: AuthService
    @Autowired private lateinit var authFactory: AuthTestDataFactory
    @Autowired private lateinit var userMapper: UserMapper
    @Autowired private lateinit var authMapper: AuthMapper
    @Autowired private lateinit var passwordUtil: PasswordUtil
    @Autowired @Qualifier("identityJdbcTemplate") private lateinit var identityJdbc: JdbcTemplate

    @BeforeEach
    fun setup() {
        properties.enabled = false
        properties.username = "admin"
        properties.email = "admin@example.com"
        properties.nickname = "Admin"
        properties.password = "123456"
    }

    @AfterEach
    fun cleanup() {
        properties.enabled = false
        properties.password = ""
    }

    @Test
    fun disabledDoesNothing() {
        properties.enabled = false

        val result = service.ensureAdminUser()

        assertThat(result).isEqualTo(AdminBootstrapResult.Disabled)
        assertThat(userMapper.findByUsername("admin")).isNull()
    }

    @Test
    fun createsAdminUserWithAuth() {
        properties.enabled = true

        val result = service.ensureAdminUser()

        assertThat(result).isEqualTo(AdminBootstrapResult.Created("admin"))
        val user = userMapper.findByUsername("admin")
        assertThat(user?.role).isEqualTo(UserRole.ADMIN.name)
        assertThat(user?.status).isEqualTo(UserStatus.ACTIVE.name)
        val auth = authMapper.findByUserId(user!!.id!!)
        assertThat(auth).isNotNull
        assertThat(passwordUtil.matches("123456", auth!!.passwordHash)).isTrue()
    }

    @Test
    fun idempotentWhenAdminAlreadyExists() {
        properties.enabled = true

        service.ensureAdminUser()
        val result = service.ensureAdminUser()

        assertThat(result).isEqualTo(AdminBootstrapResult.AlreadyExists("admin"))
        assertThat(count("users", "username", "admin")).isEqualTo(1)
        val user = userMapper.findByUsername("admin")!!
        assertThat(count("auth", "user_id", user.id!!)).isEqualTo(1)
    }

    @Test
    fun existingAdminPasswordIsResetFromEnvironment() {
        properties.enabled = true
        properties.password = "oldpass"
        service.ensureAdminUser()

        properties.password = "newpass"
        val result = service.ensureAdminUser()

        assertThat(result).isEqualTo(AdminBootstrapResult.PasswordReset("admin"))
        assertThat(authService.login(LoginRequest("admin", "newpass")).accessToken).isNotBlank()
        assertThatThrownBy { authService.login(LoginRequest("admin", "oldpass")) }
            .isInstanceOf(RuntimeException::class.java)
    }

    @Test
    fun existingAdminWithSameEnvPasswordDoesNotReset() {
        properties.enabled = true
        properties.password = "samepass"
        service.ensureAdminUser()
        val user = userMapper.findByUsername("admin")!!
        val passwordUpdatedAt = authMapper.findByUserId(user.id!!)?.passwordUpdatedAt

        val result = service.ensureAdminUser()

        assertThat(result).isEqualTo(AdminBootstrapResult.AlreadyExists("admin"))
        assertThat(count("auth", "user_id", user.id!!)).isEqualTo(1)
        assertThat(authMapper.findByUserId(user.id!!)?.passwordUpdatedAt).isEqualTo(passwordUpdatedAt)
    }

    @Test
    fun passwordResetClearsLockState() {
        properties.enabled = true
        properties.password = "oldpass"
        service.ensureAdminUser()
        val user = userMapper.findByUsername("admin")!!
        val auth = authMapper.findByUserId(user.id!!)!!
        authMapper.updateById(
            auth.copy(
                loginFailCount = 5,
                lockedUntil = LocalDateTime.now().plusMinutes(30),
            ),
        )

        properties.password = "newpass"
        service.ensureAdminUser()

        val updatedAuth = authMapper.findByUserId(user.id!!)!!
        assertThat(updatedAuth.loginFailCount).isEqualTo(0)
        assertThat(updatedAuth.lockedUntil).isNull()
        assertThat(authService.login(LoginRequest("admin", "newpass")).accessToken).isNotBlank()
    }

    @Test
    fun passwordResetRevokesRefreshSessions() {
        properties.enabled = true
        properties.password = "oldpass"
        service.ensureAdminUser()
        val oldLogin = authService.login(LoginRequest("admin", "oldpass"))

        properties.password = "newpass"
        service.ensureAdminUser()

        assertThatThrownBy { authService.refreshToken(RefreshTokenRequest(oldLogin.refreshToken)) }
            .isInstanceOf(RuntimeException::class.java)
        assertThat(authService.login(LoginRequest("admin", "newpass")).accessToken).isNotBlank()
    }

    @Test
    fun existingNonAdminUsernameFails() {
        authFactory.createUserWithPassword("admin", "Admin", "admin@example.com", "123456")
        properties.enabled = true

        assertThatThrownBy { service.ensureAdminUser() }
            .isInstanceOf(IllegalStateException::class.java)
            .hasMessageContaining("not ADMIN")
    }

    @Test
    fun existingEmailConflictFails() {
        authFactory.createUserWithPassword("other_admin", "Other", "admin@example.com", "123456")
        properties.enabled = true

        assertThatThrownBy { service.ensureAdminUser() }
            .isInstanceOf(IllegalStateException::class.java)
            .hasMessageContaining("email already belongs")
    }

    @Test
    fun existingUsernameWithDifferentEmailFails() {
        authFactory.createUserWithPassword("admin", "Admin", "old_admin@example.com", "123456")
        identityJdbc.update("UPDATE users SET role = ? WHERE username = ?", UserRole.ADMIN.name, "admin")
        properties.enabled = true

        assertThatThrownBy { service.ensureAdminUser() }
            .isInstanceOf(IllegalStateException::class.java)
            .hasMessageContaining("different email")
    }

    @Test
    fun enabledWithoutPasswordFails() {
        properties.enabled = true
        properties.password = ""

        assertThatThrownBy { service.ensureAdminUser() }
            .isInstanceOf(IllegalStateException::class.java)
            .hasMessageContaining("password")
    }

    @Test
    fun invalidPasswordLengthFails() {
        properties.enabled = true
        properties.password = "12345"

        assertThatThrownBy { service.ensureAdminUser() }
            .isInstanceOf(IllegalStateException::class.java)
            .hasMessageContaining("password")

        properties.password = "123456789012345678901"
        assertThatThrownBy { service.ensureAdminUser() }
            .isInstanceOf(IllegalStateException::class.java)
            .hasMessageContaining("password")
    }

    private fun count(table: String, column: String, value: Any): Int =
        identityJdbc.queryForObject("SELECT COUNT(*) FROM $table WHERE $column = ?", Int::class.java, value) ?: 0
}
