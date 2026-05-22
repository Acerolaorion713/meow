package com.meow.gateway

import com.meow.auth.fixture.AuthTestDataFactory
import com.meow.common.util.TestSql
import com.meow.community.fixture.CommunityTestDataFactory
import com.meow.gateway.internal.mapper.record.CommunityFollowsMapper
import com.meow.gateway.transaction.AddCommunityFollowCommand
import com.meow.gateway.transaction.AddCommunityFollowResult
import com.meow.gateway.transaction.RemoveCommunityFollowCommand
import com.meow.gateway.transaction.RemoveCommunityFollowResult
import com.meow.gateway.transaction.addCommunityFollow
import com.meow.gateway.transaction.removeCommunityFollow
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.jdbc.Sql
import org.springframework.test.context.jdbc.Sql.ExecutionPhase
import java.util.UUID

@SpringBootTest
@ActiveProfiles("test")
@Sql(
    scripts = [TestSql.IDENTITY_SCHEMA, TestSql.CONTENT_SCHEMA, TestSql.RECORD_SCHEMA, TestSql.IDENTITY_CLEANUP, TestSql.CONTENT_CLEANUP, TestSql.RECORD_CLEANUP],
    executionPhase = ExecutionPhase.BEFORE_TEST_METHOD,
)
@Sql(scripts = [TestSql.IDENTITY_CLEANUP, TestSql.CONTENT_CLEANUP, TestSql.RECORD_CLEANUP], executionPhase = ExecutionPhase.AFTER_TEST_METHOD)
class CommunityDataTransactionTest {
    @Autowired
    private lateinit var dataGateway: DataGateway

    @Autowired
    private lateinit var authTestDataFactory: AuthTestDataFactory

    @Autowired
    private lateinit var communityTestDataFactory: CommunityTestDataFactory

    @Autowired
    private lateinit var communityFollowsMapper: CommunityFollowsMapper

    @Test
    fun followAndUnfollowShouldBeIdempotent() {
        val unique = UUID.randomUUID().toString().replace("-", "").take(8)
        val creator = authTestDataFactory.createUserWithPassword("creator_2", "Creator Two", "creator2@test.com", "123456")
        val user = authTestDataFactory.createUserWithPassword("user_2", "User Two", "user2@test.com", "123456")
        val community = communityTestDataFactory.createCommunity("Community B $unique", "community-b-$unique", creator.id!!)

        val firstFollow = dataGateway.transaction.addCommunityFollow(AddCommunityFollowCommand(user.id!!, community.id!!))
        val secondFollow = dataGateway.transaction.addCommunityFollow(AddCommunityFollowCommand(user.id!!, community.id!!))
        assertThat(firstFollow).isEqualTo(AddCommunityFollowResult.Succeeded)
        assertThat(secondFollow).isEqualTo(AddCommunityFollowResult.AlreadyFollowed)
        assertThat(communityFollowsMapper.countByCommunityId(community.id!!)).isEqualTo(1)

        val firstUnfollow = dataGateway.transaction.removeCommunityFollow(RemoveCommunityFollowCommand(user.id!!, community.id!!))
        val secondUnfollow = dataGateway.transaction.removeCommunityFollow(RemoveCommunityFollowCommand(user.id!!, community.id!!))
        assertThat(firstUnfollow).isEqualTo(RemoveCommunityFollowResult.Succeeded)
        assertThat(secondUnfollow).isEqualTo(RemoveCommunityFollowResult.NotFollowing)
    }
}
