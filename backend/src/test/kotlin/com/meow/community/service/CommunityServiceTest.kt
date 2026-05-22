package com.meow.community.service

import com.meow.auth.fixture.AuthTestDataFactory
import com.meow.common.exception.BusinessException
import com.meow.common.exception.ErrorCode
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
        val creator = authTestDataFactory.createUserWithPassword("creator_5", "Creator Five", "creator5@test.com", "123456")
        SecurityContextHolder.getContext().authentication =
            UsernamePasswordAuthenticationToken(LoginUser(creator.id!!, creator.username, creator.role), null, emptyList())

        val created = communityService.createCommunity(CreateCommunityRequest("Community E", "community-e", "desc"))
        assertThat(created.communityId).isGreaterThan(0)
        val ownerMember = communityMembersMapper.findByCommunityIdAndUserId(created.communityId, creator.id!!)
        assertThat(ownerMember).isNotNull
        assertThat(ownerMember!!.role).isEqualTo("OWNER")
        assertThat(ownerMember.status).isEqualTo("ACTIVE")

        val duplicateName = assertThrows<BusinessException> {
            communityService.createCommunity(CreateCommunityRequest("Community E", "community-e-2", "desc"))
        }
        assertThat(duplicateName.code).isEqualTo(ErrorCode.COMMUNITY_NAME_ALREADY_EXISTS.code)

        val duplicateSlug = assertThrows<BusinessException> {
            communityService.createCommunity(CreateCommunityRequest("Community E2", "community-e", "desc"))
        }
        assertThat(duplicateSlug.code).isEqualTo(ErrorCode.COMMUNITY_SLUG_ALREADY_EXISTS.code)
    }
}
