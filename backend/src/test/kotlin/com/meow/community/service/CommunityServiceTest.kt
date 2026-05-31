package com.meow.community.service

import com.meow.auth.fixture.AuthTestDataFactory
import com.meow.auth.enums.UserRole
import com.meow.common.exception.ApiErrorCodes
import com.meow.common.exception.BusinessException
import com.meow.common.util.TestSql
import com.meow.community.dto.request.CreateCommunityRequest
import com.meow.gateway.internal.mapper.content.CommunityMembersMapper
import com.meow.security.LoginUser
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
class CommunityServiceTest {
    @Autowired
    private lateinit var communityService: CommunityService

    @Autowired
    private lateinit var authTestDataFactory: AuthTestDataFactory

    @Autowired
    private lateinit var communityMembersMapper: CommunityMembersMapper

    @AfterEach
    fun clearSecurity() {
        SecurityContextHolder.clearContext()
    }

    @Test
    fun createCommunityShouldCreateOwnerAndRejectDuplicateNameAndSlug() {
        val creator = authTestDataFactory.createUserWithPassword(
            "creator_5",
            "Creator Five",
            "creator5@test.com",
            "123456",
            role = UserRole.CREATOR.name,
        )
        SecurityContextHolder.getContext().authentication =
            UsernamePasswordAuthenticationToken(LoginUser(creator.id!!, creator.username, creator.role), null, emptyList())

        val created = communityService.createCommunity(CreateCommunityRequest("Community E", "community-e", "desc"))
        assertThat(created.id).isGreaterThan(0)
        assertThat(created.followed).isTrue
        assertThat(created.followerCount).isEqualTo(1)
        val ownerMember = communityMembersMapper.findByCommunityIdAndUserId(created.id, creator.id!!)
        assertThat(ownerMember).isNotNull
        assertThat(ownerMember!!.role).isEqualTo("OWNER")
        assertThat(ownerMember.status).isEqualTo("ACTIVE")

        val duplicateName = assertThrows<BusinessException> {
            communityService.createCommunity(CreateCommunityRequest("Community E", "community-e-2", "desc"))
        }
        assertThat(duplicateName.code).isEqualTo(ApiErrorCodes.COMMUNITY_NAME_EXISTS)

        val duplicateSlug = assertThrows<BusinessException> {
            communityService.createCommunity(CreateCommunityRequest("Community E2", "community-e", "desc"))
        }
        assertThat(duplicateSlug.code).isEqualTo(ApiErrorCodes.COMMUNITY_SLUG_EXISTS)
    }

    @Test
    fun createCommunityShouldValidateRoleAndPayload() {
        val user = authTestDataFactory.createUserWithPassword("plain_user", "Plain User", "plain_user@test.com", "123456")
        SecurityContextHolder.getContext().authentication =
            UsernamePasswordAuthenticationToken(LoginUser(user.id!!, user.username, user.role), null, emptyList())

        val forbidden = assertThrows<BusinessException> {
            communityService.createCommunity(CreateCommunityRequest("Community F", "community-f", "desc"))
        }
        assertThat(forbidden.code).isEqualTo(ApiErrorCodes.FORBIDDEN)

        val creator = authTestDataFactory.createUserWithPassword(
            "creator_6",
            "Creator Six",
            "creator6@test.com",
            "123456",
            role = UserRole.CREATOR.name,
        )
        SecurityContextHolder.getContext().authentication =
            UsernamePasswordAuthenticationToken(LoginUser(creator.id!!, creator.username, creator.role), null, emptyList())

        val invalidSlug = assertThrows<BusinessException> {
            communityService.createCommunity(CreateCommunityRequest("Community G", "Bad-Slug", "desc"))
        }
        assertThat(invalidSlug.code).isEqualTo(ApiErrorCodes.PARAM_INVALID)
    }
}
