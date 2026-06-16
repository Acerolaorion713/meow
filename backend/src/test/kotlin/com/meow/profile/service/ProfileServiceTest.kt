package com.meow.profile.service

import com.meow.auth.enums.UserRole
import com.meow.auth.fixture.AuthTestDataFactory
import com.meow.common.exception.ApiErrorCodes
import com.meow.common.exception.BusinessException
import com.meow.common.util.PasswordUtil
import com.meow.common.util.TestSql
import com.meow.content.entity.Communities
import com.meow.content.entity.Resources
import com.meow.content.entity.Tutorials
import com.meow.content.entity.Videos
import com.meow.gateway.internal.mapper.content.CommunitiesMapper
import com.meow.gateway.internal.mapper.content.ResourcesMapper
import com.meow.gateway.internal.mapper.content.TutorialsMapper
import com.meow.gateway.internal.mapper.content.VideosMapper
import com.meow.gateway.internal.mapper.identity.AuthMapper
import com.meow.gateway.internal.mapper.record.CommunityFollowsMapper
import com.meow.gateway.internal.mapper.record.LikesMapper
import com.meow.gateway.internal.mapper.record.SavesMapper
import com.meow.gateway.internal.mapper.record.UserFollowsMapper
import com.meow.gateway.internal.mapper.record.UserTutorialProgressMapper
import com.meow.profile.dto.ProfileDtos
import com.meow.record.entity.CommunityFollows
import com.meow.record.entity.Likes
import com.meow.record.entity.Saves
import com.meow.record.entity.UserFollows
import com.meow.record.entity.UserTutorialProgress
import com.meow.security.LoginUser
import java.time.OffsetDateTime
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.jdbc.Sql
import org.springframework.test.context.jdbc.Sql.ExecutionPhase

@SpringBootTest
@ActiveProfiles("test")
@Sql(
    scripts = [TestSql.IDENTITY_SCHEMA, TestSql.CONTENT_SCHEMA, TestSql.RECORD_SCHEMA, TestSql.IDENTITY_CLEANUP, TestSql.CONTENT_CLEANUP, TestSql.RECORD_CLEANUP],
    executionPhase = ExecutionPhase.BEFORE_TEST_METHOD,
)
@Sql(scripts = [TestSql.IDENTITY_CLEANUP, TestSql.CONTENT_CLEANUP, TestSql.RECORD_CLEANUP], executionPhase = ExecutionPhase.AFTER_TEST_METHOD)
class ProfileServiceTest {

    @Autowired
    private lateinit var profileService: ProfileService

    @Autowired
    private lateinit var authTestDataFactory: AuthTestDataFactory

    @Autowired
    private lateinit var passwordUtil: PasswordUtil

    @Autowired
    private lateinit var tutorialsMapper: TutorialsMapper

    @Autowired
    private lateinit var videosMapper: VideosMapper

    @Autowired
    private lateinit var communitiesMapper: CommunitiesMapper

    @Autowired
    private lateinit var resourcesMapper: ResourcesMapper

    @Autowired
    private lateinit var progressMapper: UserTutorialProgressMapper

    @Autowired
    private lateinit var savesMapper: SavesMapper

    @Autowired
    private lateinit var authMapper: AuthMapper

    @Autowired
    private lateinit var likesMapper: LikesMapper

    @Autowired
    private lateinit var userFollowsMapper: UserFollowsMapper

    @Autowired
    private lateinit var communityFollowsMapper: CommunityFollowsMapper

    @AfterEach
    fun clearSecurity() {
        SecurityContextHolder.clearContext()
    }

    // ──────────────────────────────────────────────
    // 7.1  getProfileOverview
    // ──────────────────────────────────────────────

    @Test
    fun `getProfileOverview should return user and stats`() {
        val user = authTestDataFactory.createUserWithPassword("alice", "Alice", "alice@test.com", "123456")
        loginAs(user.id!!, user.username, user.role)

        val overview = profileService.getProfileOverview()

        assertThat(overview.user.id).isEqualTo(user.id)
        assertThat(overview.user.username).isEqualTo("alice")
        assertThat(overview.user.nickname).isEqualTo("Alice")
        assertThat(overview.user.email).isEqualTo("alice@test.com")
        assertThat(overview.user.role).isEqualTo("USER")
        assertThat(overview.user.status).isEqualTo("ACTIVE")
        assertThat(overview.user.level).isEqualTo(1)
        assertThat(overview.user.createdAt).isNotNull()
        assertThat(overview.user.updatedAt).isNotNull()
        assertThat(overview.stats.learningCount).isEqualTo(0)
        assertThat(overview.stats.savedTutorialCount).isEqualTo(0)
        assertThat(overview.stats.likedTutorialCount).isEqualTo(0)
    }

    @Test
    fun `getProfileOverview should throw STATUS_INVALID for disabled user`() {
        val user = authTestDataFactory.createUserWithPassword("disabled1", "Disabled", "disabled1@test.com", "123456", status = "DISABLED")
        loginAs(user.id!!, user.username, user.role)

        val ex = assertThrows<BusinessException> { profileService.getProfileOverview() }
        assertThat(ex.code).isEqualTo(ApiErrorCodes.STATUS_INVALID)
    }

    @Test
    fun `getProfileOverview should throw when not authenticated`() {
        val ex = assertThrows<BusinessException> { profileService.getProfileOverview() }
        assertThat(ex.code).isEqualTo(ApiErrorCodes.ACCESS_TOKEN_MISSING)
    }

    // ──────────────────────────────────────────────
    // 7.2  updateProfile
    // ──────────────────────────────────────────────

    @Test
    fun `updateProfile should update nickname`() {
        val user = authTestDataFactory.createUserWithPassword("bob", "Bob", "bob@test.com", "123456")
        loginAs(user.id!!, user.username, user.role)

        val updated = profileService.updateProfile(ProfileDtos.UpdateProfileRequest(nickname = "Bobby"))

        assertThat(updated.nickname).isEqualTo("Bobby")
        assertThat(updated.avatarUrl).isNull()
    }

    @Test
    fun `updateProfile should clear avatar when clearAvatar is true`() {
        val user = authTestDataFactory.createUserWithPassword("carol", "Carol", "carol@test.com", "123456")
        loginAs(user.id!!, user.username, user.role)

        val updated = profileService.updateProfile(
            ProfileDtos.UpdateProfileRequest(nickname = "Carol", clearAvatar = true),
        )

        assertThat(updated.nickname).isEqualTo("Carol")
        assertThat(updated.avatarUrl).isNull()
    }

    @Test
    fun `updateProfile should reject invalid avatarUrl`() {
        val user = authTestDataFactory.createUserWithPassword("dave", "Dave", "dave@test.com", "123456")
        loginAs(user.id!!, user.username, user.role)

        val ex = assertThrows<BusinessException> {
            profileService.updateProfile(
                ProfileDtos.UpdateProfileRequest(avatarUrl = "/file/public/avatars/999/avatar.png"),
            )
        }
        assertThat(ex.code).isEqualTo(ApiErrorCodes.PARAM_INVALID)
    }

    @Test
    fun `updateProfile should reject other user avatarUrl`() {
        val user = authTestDataFactory.createUserWithPassword("avatar_owner", "Owner", "avatar_owner@test.com", "123456")
        val other = authTestDataFactory.createUserWithPassword("avatar_other", "Other", "avatar_other@test.com", "123456")
        val url = "/file/public/avatars/${other.id}/avatar.png"
        resourcesMapper.insert(
            Resources(
                url = url,
                resourceType = "AVATAR",
                ownerType = "USER",
                ownerId = other.id!!,
                visibility = "PUBLIC",
                status = "READY",
                createdBy = other.id!!,
            ),
        )
        loginAs(user.id!!, user.username, user.role)

        val ex = assertThrows<BusinessException> {
            profileService.updateProfile(ProfileDtos.UpdateProfileRequest(avatarUrl = url))
        }

        assertThat(ex.code).isEqualTo(ApiErrorCodes.PARAM_INVALID)
    }

    @Test
    fun `updateProfile should reject non ready avatarUrl`() {
        val user = authTestDataFactory.createUserWithPassword("avatar_pending", "Pending", "avatar_pending@test.com", "123456")
        val url = "/file/public/avatars/${user.id}/avatar.png"
        resourcesMapper.insert(
            Resources(
                url = url,
                resourceType = "AVATAR",
                ownerType = "USER",
                ownerId = user.id!!,
                visibility = "PUBLIC",
                status = "CREATED",
                createdBy = user.id!!,
            ),
        )
        loginAs(user.id!!, user.username, user.role)

        val ex = assertThrows<BusinessException> {
            profileService.updateProfile(ProfileDtos.UpdateProfileRequest(avatarUrl = url))
        }

        assertThat(ex.code).isEqualTo(ApiErrorCodes.PARAM_INVALID)
    }

    @Test
    fun `updateProfile should bind clear and preserve profile background url`() {
        val user = authTestDataFactory.createUserWithPassword("bg_profile", "Background", "bg_profile@test.com", "123456")
        val url = "/file/public/users/${user.id}/background.png"
        insertProfileBackgroundResource(user.id!!, url)
        loginAs(user.id!!, user.username, user.role)

        val bound = profileService.updateProfile(ProfileDtos.UpdateProfileRequest(profileBackgroundUrl = url))
        val renamed = profileService.updateProfile(ProfileDtos.UpdateProfileRequest(nickname = "Background New"))
        val cleared = profileService.updateProfile(ProfileDtos.UpdateProfileRequest(clearProfileBackground = true))

        assertThat(bound.profileBackgroundUrl).isEqualTo(url)
        assertThat(renamed.nickname).isEqualTo("Background New")
        assertThat(renamed.profileBackgroundUrl).isEqualTo(url)
        assertThat(cleared.profileBackgroundUrl).isNull()
    }

    @Test
    fun `updateProfile should reject other user profile background url`() {
        val user = authTestDataFactory.createUserWithPassword("bg_owner", "Owner", "bg_owner@test.com", "123456")
        val other = authTestDataFactory.createUserWithPassword("bg_other", "Other", "bg_other@test.com", "123456")
        val url = "/file/public/users/${user.id}/background.png"
        resourcesMapper.insert(
            Resources(
                url = url,
                resourceType = "IMAGE",
                ownerType = "USER",
                ownerId = other.id!!,
                visibility = "PUBLIC",
                status = "READY",
                createdBy = other.id!!,
            ),
        )
        loginAs(user.id!!, user.username, user.role)

        val ex = assertThrows<BusinessException> {
            profileService.updateProfile(ProfileDtos.UpdateProfileRequest(profileBackgroundUrl = url))
        }

        assertThat(ex.code).isEqualTo(ApiErrorCodes.FORBIDDEN)
    }

    @Test
    fun `updateProfile should reject tutorial cover as profile background`() {
        val user = authTestDataFactory.createUserWithPassword("bg_tutorial", "Tutorial", "bg_tutorial@test.com", "123456")
        val community = createCommunity("Bg Tutorial", "bg-tutorial")
        val tutorial = createTutorial(community.id!!, user.id!!, "Background Tutorial")
        val url = "/file/public/users/${user.id}/background.jpg"
        resourcesMapper.insert(
            Resources(
                url = url,
                resourceType = "IMAGE",
                ownerType = "TUTORIAL",
                ownerId = tutorial.id!!,
                visibility = "PUBLIC",
                status = "READY",
                createdBy = user.id!!,
            ),
        )
        loginAs(user.id!!, user.username, user.role)

        val ex = assertThrows<BusinessException> {
            profileService.updateProfile(ProfileDtos.UpdateProfileRequest(profileBackgroundUrl = url))
        }

        assertThat(ex.code).isEqualTo(ApiErrorCodes.FORBIDDEN)
    }

    @Test
    fun `updateProfile should reject non ready profile background`() {
        val user = authTestDataFactory.createUserWithPassword("bg_pending", "Pending", "bg_pending@test.com", "123456")
        val url = "/file/public/users/${user.id}/background.webp"
        resourcesMapper.insert(
            Resources(
                url = url,
                resourceType = "IMAGE",
                ownerType = "USER",
                ownerId = user.id!!,
                visibility = "PUBLIC",
                status = "CREATED",
                createdBy = user.id!!,
            ),
        )
        loginAs(user.id!!, user.username, user.role)

        val ex = assertThrows<BusinessException> {
            profileService.updateProfile(ProfileDtos.UpdateProfileRequest(profileBackgroundUrl = url))
        }

        assertThat(ex.code).isEqualTo(ApiErrorCodes.RESOURCE_NOT_READY)
    }

    @Test
    fun `updateProfile should reject invalid nickname length`() {
        val user = authTestDataFactory.createUserWithPassword("eve", "Eve", "eve@test.com", "123456")
        loginAs(user.id!!, user.username, user.role)

        val ex = assertThrows<BusinessException> {
            profileService.updateProfile(ProfileDtos.UpdateProfileRequest(nickname = "a".repeat(51)))
        }
        assertThat(ex.code).isEqualTo(ApiErrorCodes.PARAM_INVALID)
    }

    // ──────────────────────────────────────────────
    // 7.3  changePassword
    // ──────────────────────────────────────────────

    @Test
    fun `changePassword should update password successfully`() {
        val user = authTestDataFactory.createUserWithPassword("frank", "Frank", "frank@test.com", "oldPassword1")
        loginAs(user.id!!, user.username, user.role)

        profileService.changePassword(
            ProfileDtos.ChangePasswordRequest(currentPassword = "oldPassword1", newPassword = "newPassword1"),
        )

        // Verify password hash was updated
        val auth = authMapper.findByUserId(user.id!!)
        assertThat(auth).isNotNull()
        assertThat(passwordUtil.matches("newPassword1", auth!!.passwordHash)).isTrue()
        assertThat(passwordUtil.matches("oldPassword1", auth.passwordHash)).isFalse()
    }

    @Test
    fun `changePassword should reject wrong current password`() {
        val user = authTestDataFactory.createUserWithPassword("grace", "Grace", "grace@test.com", "correctPassword1")
        loginAs(user.id!!, user.username, user.role)

        val ex = assertThrows<BusinessException> {
            profileService.changePassword(
                ProfileDtos.ChangePasswordRequest(currentPassword = "wrongPassword1", newPassword = "newPassword1"),
            )
        }
        assertThat(ex.code).isEqualTo(ApiErrorCodes.ACCOUNT_OR_PASSWORD_ERROR)
    }

    @Test
    fun `changePassword should reject short new password`() {
        val user = authTestDataFactory.createUserWithPassword("hank", "Hank", "hank@test.com", "correctPassword1")
        loginAs(user.id!!, user.username, user.role)

        val ex = assertThrows<BusinessException> {
            profileService.changePassword(
                ProfileDtos.ChangePasswordRequest(currentPassword = "correctPassword1", newPassword = "12345"),
            )
        }
        assertThat(ex.code).isEqualTo(ApiErrorCodes.PARAM_INVALID)
    }

    // ──────────────────────────────────────────────
    // 7.4  disableAccount
    // ──────────────────────────────────────────────

    @Test
    fun `disableAccount should disable user successfully`() {
        val user = authTestDataFactory.createUserWithPassword("iris", "Iris", "iris@test.com", "password1")
        loginAs(user.id!!, user.username, user.role)

        profileService.disableAccount(
            ProfileDtos.DisableAccountRequest(password = "password1", confirmText = "注销账号"),
        )

        // After disable, user should not be able to access profile
        val ex = assertThrows<BusinessException> { profileService.getProfileOverview() }
        assertThat(ex.code).isEqualTo(ApiErrorCodes.STATUS_INVALID)
    }

    @Test
    fun `disableAccount should reject wrong password`() {
        val user = authTestDataFactory.createUserWithPassword("jack", "Jack", "jack@test.com", "password1")
        loginAs(user.id!!, user.username, user.role)

        val ex = assertThrows<BusinessException> {
            profileService.disableAccount(
                ProfileDtos.DisableAccountRequest(password = "wrongPassword", confirmText = "注销账号"),
            )
        }
        assertThat(ex.code).isEqualTo(ApiErrorCodes.ACCOUNT_OR_PASSWORD_ERROR)
    }

    @Test
    fun `disableAccount should reject wrong confirmText`() {
        val user = authTestDataFactory.createUserWithPassword("kate", "Kate", "kate@test.com", "password1")
        loginAs(user.id!!, user.username, user.role)

        val ex = assertThrows<BusinessException> {
            profileService.disableAccount(
                ProfileDtos.DisableAccountRequest(password = "password1", confirmText = "wrong text"),
            )
        }
        assertThat(ex.code).isEqualTo(ApiErrorCodes.PARAM_INVALID)
    }

    // ──────────────────────────────────────────────
    // 9.1  listLearning
    // ──────────────────────────────────────────────

    @Test
    fun `listLearning should return paginated learning records`() {
        val user = authTestDataFactory.createUserWithPassword("leo", "Leo", "leo@test.com", "123456")
        loginAs(user.id!!, user.username, user.role)
        val community = createCommunity("Test Community", "test-community")
        val tutorial = createTutorial(communityId = community.id!!, authorUserId = user.id!!, title = "Test Tutorial")

        val now = OffsetDateTime.now()
        progressMapper.insert(
            UserTutorialProgress(
                userId = user.id!!, tutorialId = tutorial.id!!, lastPositionMs = 5000,
                progressPercent = 0.5, currentStepIndex = 3,
                firstViewedAt = now, lastViewedAt = now, status = "IN_PROGRESS",
                createdAt = now, updatedAt = now,
            ),
        )

        val result = profileService.listLearning(1, 20, null, null, null)

        assertThat(result.items).hasSize(1)
        assertThat(result.items[0].tutorialId).isEqualTo(tutorial.id)
        assertThat(result.items[0].status).isEqualTo("IN_PROGRESS")
        assertThat(result.items[0].progressPercent).isEqualTo(0.5)
        assertThat(result.total).isEqualTo(1)
    }

    @Test
    fun `listLearning should filter by status`() {
        val user = authTestDataFactory.createUserWithPassword("mia", "Mia", "mia@test.com", "123456")
        loginAs(user.id!!, user.username, user.role)
        val community = createCommunity("Mia Community", "mia-community")
        val t1 = createTutorial(communityId = community.id!!, authorUserId = user.id!!, title = "Tutorial 1")
        val t2 = createTutorial(communityId = community.id!!, authorUserId = user.id!!, title = "Tutorial 2")

        val now = OffsetDateTime.now()
        progressMapper.insert(UserTutorialProgress(userId = user.id!!, tutorialId = t1.id!!, status = "IN_PROGRESS", createdAt = now, updatedAt = now))
        progressMapper.insert(UserTutorialProgress(userId = user.id!!, tutorialId = t2.id!!, status = "COMPLETED", completedAt = now, createdAt = now, updatedAt = now))

        val inProgress = profileService.listLearning(1, 20, "IN_PROGRESS", null, null)
        assertThat(inProgress.items).hasSize(1)
        assertThat(inProgress.items[0].tutorialId).isEqualTo(t1.id)

        val completed = profileService.listLearning(1, 20, "COMPLETED", null, null)
        assertThat(completed.items).hasSize(1)
        assertThat(completed.items[0].tutorialId).isEqualTo(t2.id)
    }

    // ──────────────────────────────────────────────
    // 9.2 / 9.3 / 9.4  delete / batch delete / clear learning
    // ──────────────────────────────────────────────

    @Test
    fun `deleteLearning should delete single learning record`() {
        val user = authTestDataFactory.createUserWithPassword("nina", "Nina", "nina@test.com", "123456")
        loginAs(user.id!!, user.username, user.role)
        val community = createCommunity("Nina Community", "nina-community")
        val tutorial = createTutorial(communityId = community.id!!, authorUserId = user.id!!, title = "Nina Tutorial")

        val now = OffsetDateTime.now()
        progressMapper.insert(UserTutorialProgress(userId = user.id!!, tutorialId = tutorial.id!!, status = "IN_PROGRESS", createdAt = now, updatedAt = now))

        profileService.deleteLearning(tutorial.id!!)

        val result = profileService.listLearning(1, 20, null, null, null)
        assertThat(result.items).isEmpty()
    }

    @Test
    fun `batchDeleteLearning should delete multiple records`() {
        val user = authTestDataFactory.createUserWithPassword("olga", "Olga", "olga@test.com", "123456")
        loginAs(user.id!!, user.username, user.role)
        val community = createCommunity("Olga Community", "olga-community")
        val t1 = createTutorial(communityId = community.id!!, authorUserId = user.id!!, title = "T1")
        val t2 = createTutorial(communityId = community.id!!, authorUserId = user.id!!, title = "T2")

        val now = OffsetDateTime.now()
        progressMapper.insert(UserTutorialProgress(userId = user.id!!, tutorialId = t1.id!!, status = "IN_PROGRESS", createdAt = now, updatedAt = now))
        progressMapper.insert(UserTutorialProgress(userId = user.id!!, tutorialId = t2.id!!, status = "IN_PROGRESS", createdAt = now, updatedAt = now))

        val result = profileService.batchDeleteLearning(ProfileDtos.BatchDeleteLearningRequest(listOf(t1.id!!, t2.id!!)))
        assertThat(result.deletedCount).isEqualTo(2)

        val remaining = profileService.listLearning(1, 20, null, null, null)
        assertThat(remaining.items).isEmpty()
    }

    @Test
    fun `clearLearning should delete all records`() {
        val user = authTestDataFactory.createUserWithPassword("paul", "Paul", "paul@test.com", "123456")
        loginAs(user.id!!, user.username, user.role)
        val community = createCommunity("Paul Community", "paul-community")
        val t1 = createTutorial(communityId = community.id!!, authorUserId = user.id!!, title = "P1")
        val t2 = createTutorial(communityId = community.id!!, authorUserId = user.id!!, title = "P2")

        val now = OffsetDateTime.now()
        progressMapper.insert(UserTutorialProgress(userId = user.id!!, tutorialId = t1.id!!, status = "IN_PROGRESS", createdAt = now, updatedAt = now))
        progressMapper.insert(UserTutorialProgress(userId = user.id!!, tutorialId = t2.id!!, status = "COMPLETED", createdAt = now, updatedAt = now))

        val result = profileService.clearLearning()
        assertThat(result.deletedCount).isEqualTo(2)
    }

    // ──────────────────────────────────────────────
    // 10.1  listSaves
    // ──────────────────────────────────────────────

    @Test
    fun `listSaves should return paginated saves`() {
        val user = authTestDataFactory.createUserWithPassword("quinn", "Quinn", "quinn@test.com", "123456")
        loginAs(user.id!!, user.username, user.role)
        val community = createCommunity("Quinn Community", "quinn-community")
        val tutorial = createTutorial(communityId = community.id!!, authorUserId = user.id!!, title = "Saved Tutorial")

        savesMapper.insert(Saves(userId = user.id!!, tutorialId = tutorial.id!!, createdAt = OffsetDateTime.now()))

        val result = profileService.listSaves(1, 20, null, null)

        assertThat(result.items).hasSize(1)
        assertThat(result.items[0].tutorialId).isEqualTo(tutorial.id)
        assertThat(result.items[0].tutorial.title).isEqualTo("Saved Tutorial")
    }

    // ──────────────────────────────────────────────
    // 11.1  listLikes
    // ──────────────────────────────────────────────

    @Test
    fun `listLikes should return paginated likes`() {
        val user = authTestDataFactory.createUserWithPassword("rose", "Rose", "rose@test.com", "123456")
        loginAs(user.id!!, user.username, user.role)
        val community = createCommunity("Rose Community", "rose-community")
        val tutorial = createTutorial(communityId = community.id!!, authorUserId = user.id!!, title = "Liked Tutorial")

        likesMapper.insert(Likes(userId = user.id!!, tutorialId = tutorial.id!!, createdAt = OffsetDateTime.now()))

        val result = profileService.listLikes(1, 5, null)

        assertThat(result.items).hasSize(1)
        assertThat(result.items[0].tutorialId).isEqualTo(tutorial.id)
        assertThat(result.items[0].tutorial.title).isEqualTo("Liked Tutorial")
    }

    // ──────────────────────────────────────────────
    // 11.2  listFollowingUsers
    // ──────────────────────────────────────────────

    @Test
    fun `listFollowingUsers should return followed users`() {
        val user = authTestDataFactory.createUserWithPassword("sam", "Sam", "sam@test.com", "123456")
        loginAs(user.id!!, user.username, user.role)
        val target = authTestDataFactory.createUserWithPassword("target1", "Target 1", "target1@test.com", "123456")

        userFollowsMapper.insert(UserFollows(followerUserId = user.id!!, targetUserId = target.id!!, createdAt = OffsetDateTime.now()))

        val result = profileService.listFollowingUsers(1, 5)

        assertThat(result.items).hasSize(1)
        assertThat(result.items[0].user.id).isEqualTo(target.id)
        assertThat(result.items[0].user.username).isEqualTo("target1")
    }

    // ──────────────────────────────────────────────
    // 11.3  listFollowingCommunities
    // ──────────────────────────────────────────────

    @Test
    fun `listFollowingCommunities should return followed communities`() {
        val user = authTestDataFactory.createUserWithPassword("tina", "Tina", "tina@test.com", "123456")
        loginAs(user.id!!, user.username, user.role)
        val community = createCommunity("Tina Community", "tina-community")

        communityFollowsMapper.insert(CommunityFollows(userId = user.id!!, communityId = community.id!!, createdAt = OffsetDateTime.now()))

        val result = profileService.listFollowingCommunities(1, 5)

        assertThat(result.items).hasSize(1)
        assertThat(result.items[0].community.id).isEqualTo(community.id)
        assertThat(result.items[0].community.name).isEqualTo("Tina Community")
    }

    @Test
    fun `listFollowingCommunities should only count active existing communities`() {
        val user = authTestDataFactory.createUserWithPassword("tina_active", "Tina Active", "tina-active@test.com", "123456")
        loginAs(user.id!!, user.username, user.role)
        val active = createCommunity("Tina Active Community", "tina-active-community")
        val archived = createCommunity("Tina Archived Community", "tina-archived-community", status = "ARCHIVED")

        communityFollowsMapper.insert(CommunityFollows(userId = user.id!!, communityId = active.id!!, createdAt = OffsetDateTime.now()))
        communityFollowsMapper.insert(CommunityFollows(userId = user.id!!, communityId = archived.id!!, createdAt = OffsetDateTime.now()))
        communityFollowsMapper.insert(CommunityFollows(userId = user.id!!, communityId = 999999L, createdAt = OffsetDateTime.now()))

        val overview = profileService.getProfileOverview()
        val result = profileService.listFollowingCommunities(1, 5)

        assertThat(overview.stats.followingCommunityCount).isEqualTo(1)
        assertThat(result.total).isEqualTo(1)
        assertThat(result.items).hasSize(1)
        assertThat(result.items[0].community.id).isEqualTo(active.id)
        assertThat(result.items[0].community.name).isEqualTo("Tina Active Community")
    }

    // ──────────────────────────────────────────────
    // 12.1  listSubmissions
    // ──────────────────────────────────────────────

    @Test
    fun `listSubmissions should return own tutorials`() {
        val user = authTestDataFactory.createUserWithPassword("uma", "Uma", "uma@test.com", "123456")
        loginAs(user.id!!, user.username, user.role)
        val community = createCommunity("Uma Community", "uma-community")
        createTutorial(communityId = community.id!!, authorUserId = user.id!!, title = "My Draft", status = "DRAFT", reviewStatus = "DRAFT")

        val result = profileService.listSubmissions(1, 20, null, null, null, null)

        assertThat(result.items).hasSize(1)
        assertThat(result.items[0].title).isEqualTo("My Draft")
        assertThat(result.items[0].status).isEqualTo("DRAFT")
    }

    @Test
    fun `listSubmissions should filter by status`() {
        val user = authTestDataFactory.createUserWithPassword("victor", "Victor", "victor@test.com", "123456")
        loginAs(user.id!!, user.username, user.role)
        val community = createCommunity("Victor Community", "victor-community")
        createTutorial(communityId = community.id!!, authorUserId = user.id!!, title = "Draft T", status = "DRAFT", reviewStatus = "DRAFT")
        createTutorial(communityId = community.id!!, authorUserId = user.id!!, title = "Published T", status = "PUBLISHED", reviewStatus = "APPROVED")

        val drafts = profileService.listSubmissions(1, 20, "DRAFT", null, null, null)
        assertThat(drafts.items).hasSize(1)
        assertThat(drafts.items[0].title).isEqualTo("Draft T")

        val published = profileService.listSubmissions(1, 20, "PUBLISHED", null, null, null)
        assertThat(published.items).hasSize(1)
        assertThat(published.items[0].title).isEqualTo("Published T")
    }

    // ──────────────────────────────────────────────
    // 14.1  getPublicProfile
    // ──────────────────────────────────────────────

    @Test
    fun `getPublicProfile should return public user info for anonymous viewer`() {
        val user = authTestDataFactory.createUserWithPassword("wendy", "Wendy", "wendy@test.com", "123456")

        val profile = profileService.getPublicProfile(user.id!!)

        assertThat(profile.user.id).isEqualTo(user.id)
        assertThat(profile.user.username).isEqualTo("wendy")
        assertThat(profile.user.nickname).isEqualTo("Wendy")
        assertThat(profile.user.avatarUrl).isNull()
        assertThat(profile.user.level).isEqualTo(1)
        assertThat(profile.user.createdAt).isNotNull()
        assertThat(profile.viewerState.authenticated).isFalse()
        assertThat(profile.viewerState.self).isFalse()
        assertThat(profile.viewerState.followed).isFalse()
    }

    @Test
    fun `getProfileOverview and getPublicProfile should return profile background url`() {
        val user = authTestDataFactory.createUserWithPassword("public_bg", "Public Background", "public_bg@test.com", "123456")
        val url = "/file/public/users/${user.id}/background.jpg"
        insertProfileBackgroundResource(user.id!!, url)
        loginAs(user.id!!, user.username, user.role)
        val updated = profileService.updateProfile(ProfileDtos.UpdateProfileRequest(profileBackgroundUrl = url))
        val overview = profileService.getProfileOverview()
        SecurityContextHolder.clearContext()

        val publicProfile = profileService.getPublicProfile(user.id!!)

        assertThat(updated.profileBackgroundUrl).isEqualTo(url)
        assertThat(overview.user.profileBackgroundUrl).isEqualTo(url)
        assertThat(publicProfile.user.profileBackgroundUrl).isEqualTo(url)
    }

    @Test
    fun `getPublicProfile should return viewerState for authenticated viewer`() {
        val target = authTestDataFactory.createUserWithPassword("xena", "Xena", "xena@test.com", "123456")
        val viewer = authTestDataFactory.createUserWithPassword("yuri", "Yuri", "yuri@test.com", "123456")
        loginAs(viewer.id!!, viewer.username, viewer.role)

        val profile = profileService.getPublicProfile(target.id!!)

        assertThat(profile.viewerState.authenticated).isTrue()
        assertThat(profile.viewerState.self).isFalse()
        assertThat(profile.viewerState.followed).isFalse()
    }

    @Test
    fun `getPublicProfile should detect self`() {
        val user = authTestDataFactory.createUserWithPassword("zack", "Zack", "zack@test.com", "123456")
        loginAs(user.id!!, user.username, user.role)

        val profile = profileService.getPublicProfile(user.id!!)

        assertThat(profile.viewerState.authenticated).isTrue()
        assertThat(profile.viewerState.self).isTrue()
        assertThat(profile.viewerState.followed).isFalse()
    }

    @Test
    fun `getPublicProfile should throw NOT_FOUND for nonexistent user`() {
        val ex = assertThrows<BusinessException> { profileService.getPublicProfile(999999L) }
        assertThat(ex.code).isEqualTo(ApiErrorCodes.NOT_FOUND)
    }

    // ──────────────────────────────────────────────
    // 14.2  listPublicTutorials
    // ──────────────────────────────────────────────

    @Test
    fun `listPublicTutorials should return published tutorials`() {
        val author = authTestDataFactory.createUserWithPassword("author1", "Author 1", "author1@test.com", "123456")
        val community = createCommunity("Author Community", "author-community")
        val now = OffsetDateTime.now()
        val t = Tutorials(
            communityId = community.id!!, authorUserId = author.id!!, title = "Published Tutorial",
            status = "PUBLISHED", reviewStatus = "APPROVED", publishedAt = now, createdAt = now, updatedAt = now,
        )
        tutorialsMapper.insert(t)
        val video = Videos(
            tutorialId = t.id!!,
            role = "PRIMARY",
            sortOrder = 0,
            playbackType = "HLS",
            status = "CREATED",
        )
        videosMapper.insert(video)
        videosMapper.markReady(
            video.id!!,
            "/file/public/videos/${t.id}/hls/master.m3u8",
            null,
            1000,
            null,
            null,
            now,
        )
        tutorialsMapper.updatePrimaryVideo(t.id!!, video.id!!)

        val result = profileService.listPublicTutorials(author.id!!, 1, 20, null, null)

        assertThat(result.items).hasSize(1)
        assertThat(result.items[0].title).isEqualTo("Published Tutorial")
        assertThat(result.items[0].author.id).isEqualTo(author.id)
    }

    @Test
    fun `listPublicTutorials should not return drafts`() {
        val author = authTestDataFactory.createUserWithPassword("author2", "Author 2", "author2@test.com", "123456")
        val community = createCommunity("Author2 Community", "author2-community")
        val now = OffsetDateTime.now()
        val draft = Tutorials(
            communityId = community.id!!, authorUserId = author.id!!, title = "Draft Tutorial",
            status = "DRAFT", reviewStatus = "DRAFT", createdAt = now, updatedAt = now,
        )
        tutorialsMapper.insert(draft)

        val result = profileService.listPublicTutorials(author.id!!, 1, 20, null, null)
        assertThat(result.items).isEmpty()
    }

    // ──────────────────────────────────────────────
    // 14.3 / 14.4  followUser / unfollowUser
    // ──────────────────────────────────────────────

    @Test
    fun `followUser should follow target user`() {
        val follower = authTestDataFactory.createUserWithPassword("f1", "Follower 1", "f1@test.com", "123456")
        val target = authTestDataFactory.createUserWithPassword("t1", "Target 1", "t1@test.com", "123456")
        loginAs(follower.id!!, follower.username, follower.role)

        val result = profileService.followUser(target.id!!)

        assertThat(result.followed).isTrue()
        assertThat(result.followerCount).isEqualTo(1)
    }

    @Test
    fun `followUser should reject self-follow`() {
        val user = authTestDataFactory.createUserWithPassword("f2", "Follower 2", "f2@test.com", "123456")
        loginAs(user.id!!, user.username, user.role)

        val ex = assertThrows<BusinessException> { profileService.followUser(user.id!!) }
        assertThat(ex.code).isEqualTo(ApiErrorCodes.SELF_OPERATION_NOT_ALLOWED)
    }

    @Test
    fun `unfollowUser should unfollow target user`() {
        val follower = authTestDataFactory.createUserWithPassword("f3", "Follower 3", "f3@test.com", "123456")
        val target = authTestDataFactory.createUserWithPassword("t3", "Target 3", "t3@test.com", "123456")
        loginAs(follower.id!!, follower.username, follower.role)

        profileService.followUser(target.id!!)
        val result = profileService.unfollowUser(target.id!!)

        assertThat(result.followed).isFalse()
        assertThat(result.followerCount).isEqualTo(0)
    }

    @Test
    fun `followUser should reject nonexistent user`() {
        val follower = authTestDataFactory.createUserWithPassword("f4", "Follower 4", "f4@test.com", "123456")
        loginAs(follower.id!!, follower.username, follower.role)

        val ex = assertThrows<BusinessException> { profileService.followUser(999999L) }
        assertThat(ex.code).isEqualTo(ApiErrorCodes.NOT_FOUND)
    }

    // ──────────────────────────────────────────────
    // Helpers
    // ──────────────────────────────────────────────

    private fun loginAs(userId: Long, username: String, role: String) {
        SecurityContextHolder.getContext().authentication =
            UsernamePasswordAuthenticationToken(LoginUser(userId, username, role), null, emptyList())
    }

    private fun createCommunity(name: String, slug: String, status: String = "ACTIVE"): Communities {
        val now = OffsetDateTime.now()
        val c = Communities(name = name, slug = slug, status = status, createdBy = 1, createdAt = now, updatedAt = now)
        communitiesMapper.insert(c)
        return c
    }

    private fun createTutorial(
        communityId: Long,
        authorUserId: Long,
        title: String,
        status: String = "PUBLISHED",
        reviewStatus: String = "APPROVED",
    ): Tutorials {
        val now = OffsetDateTime.now()
        val t = Tutorials(
            communityId = communityId, authorUserId = authorUserId, title = title,
            status = status, reviewStatus = reviewStatus, publishedAt = if (status == "PUBLISHED") now else null,
            createdAt = now, updatedAt = now,
        )
        tutorialsMapper.insert(t)
        return t
    }

    private fun insertProfileBackgroundResource(userId: Long, url: String) {
        resourcesMapper.insert(
            Resources(
                url = url,
                resourceType = "IMAGE",
                ownerType = "USER",
                ownerId = userId,
                visibility = "PUBLIC",
                status = "READY",
                createdBy = userId,
            ),
        )
    }
}
