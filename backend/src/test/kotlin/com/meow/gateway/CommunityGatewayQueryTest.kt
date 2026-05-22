package com.meow.gateway

import com.meow.auth.fixture.AuthTestDataFactory
import com.meow.common.util.TestSql
import com.meow.community.fixture.CommunityTestDataFactory
import com.meow.gateway.query.ListCommunitiesQuery
import com.meow.gateway.query.listCommunities
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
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
class CommunityGatewayQueryTest {
    @Autowired
    private lateinit var dataGateway: DataGateway

    @Autowired
    private lateinit var authTestDataFactory: AuthTestDataFactory

    @Autowired
    private lateinit var communityTestDataFactory: CommunityTestDataFactory

    @Test
    fun listCommunitiesShouldReturnCreatorSummaryAndFollowerCount() {
        val creator = authTestDataFactory.createUserWithPassword("creator_1", "Creator One", "creator1@test.com", "123456")
        val follower = authTestDataFactory.createUserWithPassword("follower_1", "Follower One", "follower1@test.com", "123456")
        val community = communityTestDataFactory.createCommunity("Community A", "community-a", creator.id!!)
        communityTestDataFactory.addOwner(community.id!!, creator.id!!)
        communityTestDataFactory.follow(community.id!!, follower.id!!)

        val result = dataGateway.query.listCommunities(ListCommunitiesQuery(page = 1, size = 10))

        assertThat(result.items).hasSize(1)
        val item = result.items.first()
        assertThat(item.creator?.username).isEqualTo("creator_1")
        assertThat(item.followerCount).isEqualTo(1)
    }
}
