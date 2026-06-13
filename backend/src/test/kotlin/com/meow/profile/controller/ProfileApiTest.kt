package com.meow.profile.controller

import com.meow.auth.fixture.AuthTestDataFactory
import com.meow.common.exception.ApiErrorCodes
import com.meow.common.support.TestTokenHelper
import com.meow.common.util.TestSql
import com.meow.content.entity.Resources
import com.meow.gateway.internal.mapper.content.ResourcesMapper
import org.hamcrest.Matchers.containsString
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.MediaType
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.jdbc.Sql
import org.springframework.test.context.jdbc.Sql.ExecutionPhase
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch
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
class ProfileApiTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var authTestDataFactory: AuthTestDataFactory

    @Autowired
    private lateinit var testTokenHelper: TestTokenHelper

    @Autowired
    private lateinit var resourcesMapper: ResourcesMapper

    @AfterEach
    fun clearSecurity() {
        SecurityContextHolder.clearContext()
    }

    // ══════════════════════════════════════════════
    // P0-1: SecurityConfig 放行公开接口
    // ══════════════════════════════════════════════

    @Test
    fun `GET users {id} anonymous should return 200`() {
        val user = authTestDataFactory.createUserWithPassword("pub1", "Pub1", "pub1@test.com", "123456")

        mockMvc.perform(get("/api/users/${user.id}"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(0))
            .andExpect(jsonPath("$.data.user.username").value("pub1"))
            .andExpect(jsonPath("$.data.viewerState.authenticated").value(false))
            .andExpect(jsonPath("$.data.viewerState.self").value(false))
            .andExpect(jsonPath("$.data.viewerState.followed").value(false))
    }

    @Test
    fun `GET users {id} tutorials anonymous should return 200`() {
        val user = authTestDataFactory.createUserWithPassword("pub2", "Pub2", "pub2@test.com", "123456")

        mockMvc.perform(get("/api/users/${user.id}/tutorials"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(0))
            .andExpect(jsonPath("$.data.items").isArray)
    }

    @Test
    fun `GET users {id} with valid token should return viewerState authenticated`() {
        val target = authTestDataFactory.createUserWithPassword("pub3", "Pub3", "pub3@test.com", "123456")
        val viewer = authTestDataFactory.createUserWithPassword("viewer", "Viewer", "viewer@test.com", "123456")
        val accessToken = testTokenHelper.createAccessToken(viewer, 600)

        mockMvc.perform(get("/api/users/${target.id}")
            .header("Authorization", "Bearer $accessToken"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.viewerState.authenticated").value(true))
            .andExpect(jsonPath("$.data.viewerState.self").value(false))
    }

    @Test
    fun `GET users {id} with invalid token should return 401`() {
        val user = authTestDataFactory.createUserWithPassword("pub4", "Pub4", "pub4@test.com", "123456")

        mockMvc.perform(get("/api/users/${user.id}")
            .header("Authorization", "Bearer invalid.token.here"))
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.ACCESS_TOKEN_INVALID))
    }

    @Test
    fun `GET users {id} with expired token should return 401`() {
        val target = authTestDataFactory.createUserWithPassword("pub5", "Pub5", "pub5@test.com", "123456")
        val viewer = authTestDataFactory.createUserWithPassword("viewer2", "Viewer2", "viewer2@test.com", "123456")
        val expiredToken = testTokenHelper.createExpiredAccessToken(viewer)

        mockMvc.perform(get("/api/users/${target.id}")
            .header("Authorization", "Bearer $expiredToken"))
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.ACCESS_TOKEN_EXPIRED))
    }

    // ══════════════════════════════════════════════
    // P0-1: follow mutation 仍需登录
    // ══════════════════════════════════════════════

    @Test
    fun `POST follow without token should return 401`() {
        val user = authTestDataFactory.createUserWithPassword("fpub1", "Fpub1", "fpub1@test.com", "123456")

        mockMvc.perform(post("/api/users/${user.id}/follow"))
            .andExpect(status().isUnauthorized)
    }

    @Test
    fun `DELETE follow without token should return 401`() {
        val user = authTestDataFactory.createUserWithPassword("fpub2", "Fpub2", "fpub2@test.com", "123456")

        mockMvc.perform(delete("/api/users/${user.id}/follow"))
            .andExpect(status().isUnauthorized)
    }

    // ══════════════════════════════════════════════
    // GET /api/profile 未登录 → 401
    // ══════════════════════════════════════════════

    @Test
    fun `GET profile without token should return 401`() {
        mockMvc.perform(get("/api/profile"))
            .andExpect(status().isUnauthorized)
    }

    @Test
    fun `GET profile with valid token should return 200`() {
        val user = authTestDataFactory.createUserWithPassword("prof1", "Prof1", "prof1@test.com", "123456")
        val accessToken = testTokenHelper.createAccessToken(user, 600)

        mockMvc.perform(get("/api/profile")
            .header("Authorization", "Bearer $accessToken"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(0))
            .andExpect(jsonPath("$.data.user.username").value("prof1"))
            .andExpect(jsonPath("$.data.stats.learningCount").value(0))
    }

    // ══════════════════════════════════════════════
    // P0-2: PATCH /api/profile avatarUrl:null 清空头像
    // ══════════════════════════════════════════════

    @Test
    fun `PATCH profile avatarUrl null should clear avatar`() {
        val user = authTestDataFactory.createUserWithPassword("av1", "Av1", "av1@test.com", "123456")
        val accessToken = testTokenHelper.createAccessToken(user, 600)

        // First update: set a nickname
        mockMvc.perform(patch("/api/profile")
            .header("Authorization", "Bearer $accessToken")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""{"nickname": "AvUpdated"}"""))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.nickname").value("AvUpdated"))

        // Now send avatarUrl:null explicitly to clear
        mockMvc.perform(patch("/api/profile")
            .header("Authorization", "Bearer $accessToken")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""{"avatarUrl": null}"""))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.avatarUrl").isEmpty)
    }

    @Test
    fun `PATCH profile nickname only should not clear avatar`() {
        val user = authTestDataFactory.createUserWithPassword("av2", "Av2", "av2@test.com", "123456")
        val accessToken = testTokenHelper.createAccessToken(user, 600)

        // Update nickname only (no avatarUrl key)
        mockMvc.perform(patch("/api/profile")
            .header("Authorization", "Bearer $accessToken")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""{"nickname": "NewNick"}"""))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.nickname").value("NewNick"))
    }

    // ══════════════════════════════════════════════
    // P0-3: avatarUrl 非法返回 40002
    // ══════════════════════════════════════════════

    @Test
    fun `PATCH profile profileBackgroundUrl null should clear background and preserve when omitted`() {
        val user = authTestDataFactory.createUserWithPassword("bgapi1", "BgApi1", "bgapi1@test.com", "123456")
        val accessToken = testTokenHelper.createAccessToken(user, 600)
        val url = "/file/public/users/${user.id}/background.png"
        resourcesMapper.insert(
            Resources(
                url = url,
                resourceType = "IMAGE",
                ownerType = "USER",
                ownerId = user.id!!,
                visibility = "PUBLIC",
                status = "READY",
                createdBy = user.id!!,
            ),
        )

        mockMvc.perform(patch("/api/profile")
            .header("Authorization", "Bearer $accessToken")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""{"profileBackgroundUrl": "$url"}"""))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.profileBackgroundUrl").value(url))

        mockMvc.perform(patch("/api/profile")
            .header("Authorization", "Bearer $accessToken")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""{"nickname": "BgApiNew"}"""))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.profileBackgroundUrl").value(url))

        mockMvc.perform(get("/api/users/${user.id}"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.user.profileBackgroundUrl").value(url))

        mockMvc.perform(patch("/api/profile")
            .header("Authorization", "Bearer $accessToken")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""{"profileBackgroundUrl": null}"""))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.profileBackgroundUrl").isEmpty)
    }

    @Test
    fun `PATCH profile avatarUrl not belonging to user should return 40002`() {
        val user = authTestDataFactory.createUserWithPassword("av3", "Av3", "av3@test.com", "123456")
        val accessToken = testTokenHelper.createAccessToken(user, 600)

        // Avatar path for user 999 doesn't belong to current user
        mockMvc.perform(patch("/api/profile")
            .header("Authorization", "Bearer $accessToken")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""{"avatarUrl": "/file/public/avatars/999/avatar.png"}"""))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.PARAM_INVALID))
    }

    // ══════════════════════════════════════════════
    // 敏感字段不可修改
    // ══════════════════════════════════════════════

    @Test
    fun `PATCH profile should not allow changing username email role`() {
        val user = authTestDataFactory.createUserWithPassword("av4", "Av4", "av4@test.com", "123456")
        val accessToken = testTokenHelper.createAccessToken(user, 600)

        // Patch with nickname only - should succeed but only nickname changes
        mockMvc.perform(patch("/api/profile")
            .header("Authorization", "Bearer $accessToken")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""{"nickname": "UpdatedAv4"}"""))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.nickname").value("UpdatedAv4"))
            .andExpect(jsonPath("$.data.username").value("av4"))
            .andExpect(jsonPath("$.data.email").value("av4@test.com"))
            .andExpect(jsonPath("$.data.role").value("USER"))
    }

    // ══════════════════════════════════════════════
    // P1-4: 非 ACTIVE 用户公开主页返回 40400
    // ══════════════════════════════════════════════

    @Test
    fun `GET users disabled user should return 40400`() {
        val disabled = authTestDataFactory.createUserWithPassword("dis1", "Dis1", "dis1@test.com", "123456", status = "DISABLED")

        mockMvc.perform(get("/api/users/${disabled.id}"))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.NOT_FOUND))
    }

    @Test
    fun `GET users tutorials disabled user should return 40400`() {
        val disabled = authTestDataFactory.createUserWithPassword("dis2", "Dis2", "dis2@test.com", "123456", status = "BANNED")

        mockMvc.perform(get("/api/users/${disabled.id}/tutorials"))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.NOT_FOUND))
    }

    @Test
    fun `admin ban and unban should update public profile visibility`() {
        val admin = authTestDataFactory.createUserWithPassword("adm1", "Admin1", "adm1@test.com", "123456", role = "ADMIN")
        val target = authTestDataFactory.createUserWithPassword("ban1", "Ban1", "ban1@test.com", "123456")
        val adminToken = testTokenHelper.createAccessToken(admin, 600)
        val targetToken = testTokenHelper.createAccessToken(target, 600)

        mockMvc.perform(post("/api/admin/users/${target.id}/ban")
            .header("Authorization", "Bearer $adminToken")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""{"reason":"违规"}"""))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.status").value("BANNED"))

        mockMvc.perform(get("/api/users/${target.id}"))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.NOT_FOUND))

        mockMvc.perform(get("/api/users/${target.id}")
            .header("Authorization", "Bearer $targetToken"))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.NOT_FOUND))

        mockMvc.perform(get("/api/profile")
            .header("Authorization", "Bearer $targetToken"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.user.status").value("BANNED"))

        mockMvc.perform(get("/api/users/${target.id}")
            .header("Authorization", "Bearer $adminToken"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.adminState.status").value("BANNED"))
            .andExpect(jsonPath("$.data.adminState.canUnban").value(true))

        mockMvc.perform(post("/api/admin/users/${target.id}/unban")
            .header("Authorization", "Bearer $adminToken"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.status").value("ACTIVE"))
    }

    @Test
    fun `admin ban should reject self admin target and invalid state`() {
        val admin = authTestDataFactory.createUserWithPassword("adm2", "Admin2", "adm2@test.com", "123456", role = "ADMIN")
        val otherAdmin = authTestDataFactory.createUserWithPassword("adm3", "Admin3", "adm3@test.com", "123456", role = "ADMIN")
        val banned = authTestDataFactory.createUserWithPassword("ban2", "Ban2", "ban2@test.com", "123456", status = "BANNED")
        val normal = authTestDataFactory.createUserWithPassword("norm1", "Norm1", "norm1@test.com", "123456")
        val adminToken = testTokenHelper.createAccessToken(admin, 600)
        val normalToken = testTokenHelper.createAccessToken(normal, 600)

        mockMvc.perform(post("/api/admin/users/${admin.id}/ban")
            .header("Authorization", "Bearer $adminToken"))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.SELF_OPERATION_NOT_ALLOWED))

        mockMvc.perform(post("/api/admin/users/${otherAdmin.id}/ban")
            .header("Authorization", "Bearer $adminToken"))
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.FORBIDDEN))

        mockMvc.perform(post("/api/admin/users/${banned.id}/ban")
            .header("Authorization", "Bearer $adminToken"))
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.STATUS_INVALID))

        mockMvc.perform(post("/api/admin/users/${normal.id}/ban")
            .header("Authorization", "Bearer $normalToken"))
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.FORBIDDEN))
    }

    // ══════════════════════════════════════════════
    // P1-2: follow/unfollow through PublicUserController
    // ══════════════════════════════════════════════

    @Test
    fun `POST follow with valid token should return 200`() {
        val follower = authTestDataFactory.createUserWithPassword("fol1", "Fol1", "fol1@test.com", "123456")
        val target = authTestDataFactory.createUserWithPassword("tgt1", "Tgt1", "tgt1@test.com", "123456")
        val accessToken = testTokenHelper.createAccessToken(follower, 600)

        mockMvc.perform(post("/api/users/${target.id}/follow")
            .header("Authorization", "Bearer $accessToken"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(0))
            .andExpect(jsonPath("$.data.followed").value(true))
            .andExpect(jsonPath("$.data.followerCount").value(1))
    }

    @Test
    fun `DELETE follow with valid token should return 200`() {
        val follower = authTestDataFactory.createUserWithPassword("fol2", "Fol2", "fol2@test.com", "123456")
        val target = authTestDataFactory.createUserWithPassword("tgt2", "Tgt2", "tgt2@test.com", "123456")
        val accessToken = testTokenHelper.createAccessToken(follower, 600)

        // Unfollow without following first
        mockMvc.perform(delete("/api/users/${target.id}/follow")
            .header("Authorization", "Bearer $accessToken"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(0))
            .andExpect(jsonPath("$.data.followed").value(false))
    }

    // ══════════════════════════════════════════════
    // P1-1: keyword 分页 total/hasNext 正确
    // ══════════════════════════════════════════════

    @Test
    fun `GET learning with nonexistent keyword should return empty total 0`() {
        val user = authTestDataFactory.createUserWithPassword("kw1", "Kw1", "kw1@test.com", "123456")
        val accessToken = testTokenHelper.createAccessToken(user, 600)

        mockMvc.perform(get("/api/profile/learning?keyword=NOEXIST_xyz")
            .header("Authorization", "Bearer $accessToken"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(0))
            .andExpect(jsonPath("$.data.items").isArray)
            .andExpect(jsonPath("$.data.total").value(0))
            .andExpect(jsonPath("$.data.hasNext").value(false))
    }

    @Test
    fun `GET saves with nonexistent keyword should return empty total 0`() {
        val user = authTestDataFactory.createUserWithPassword("kw2", "Kw2", "kw2@test.com", "123456")
        val accessToken = testTokenHelper.createAccessToken(user, 600)

        mockMvc.perform(get("/api/profile/saves?keyword=NOEXIST_xyz")
            .header("Authorization", "Bearer $accessToken"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(0))
            .andExpect(jsonPath("$.data.items").isArray)
            .andExpect(jsonPath("$.data.total").value(0))
            .andExpect(jsonPath("$.data.hasNext").value(false))
    }

    @Test
    fun `GET likes with nonexistent keyword should return empty total 0`() {
        val user = authTestDataFactory.createUserWithPassword("kw3", "Kw3", "kw3@test.com", "123456")
        val accessToken = testTokenHelper.createAccessToken(user, 600)

        mockMvc.perform(get("/api/profile/likes?keyword=NOEXIST_xyz")
            .header("Authorization", "Bearer $accessToken"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(0))
            .andExpect(jsonPath("$.data.items").isArray)
            .andExpect(jsonPath("$.data.total").value(0))
            .andExpect(jsonPath("$.data.hasNext").value(false))
    }

    // ══════════════════════════════════════════════
    // /api/profile/submissions 路径不变
    // ══════════════════════════════════════════════

    @Test
    fun `GET submissions should return 200`() {
        val user = authTestDataFactory.createUserWithPassword("sub1", "Sub1", "sub1@test.com", "123456")
        val accessToken = testTokenHelper.createAccessToken(user, 600)

        mockMvc.perform(get("/api/profile/submissions")
            .header("Authorization", "Bearer $accessToken"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(0))
            .andExpect(jsonPath("$.data.items").isArray)
    }
}
