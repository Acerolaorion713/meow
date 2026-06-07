package com.meow.gateway

import com.meow.auth.fixture.AuthTestDataFactory
import com.meow.common.util.TestSql
import com.meow.community.fixture.CommunityTestDataFactory
import com.meow.content.entity.Tutorials
import com.meow.content.entity.Videos
import com.meow.gateway.internal.mapper.content.TutorialsMapper
import com.meow.gateway.internal.mapper.content.VideosMapper
import com.meow.gateway.query.SearchQuery
import com.meow.gateway.query.SearchSort
import com.meow.gateway.query.SearchType
import com.meow.gateway.query.TutorialSearchSnapshot
import com.meow.gateway.query.search
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.jdbc.core.JdbcTemplate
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
class SearchDataGatewayQueryTest {
    @Autowired private lateinit var dataGateway: DataGateway
    @Autowired private lateinit var authFactory: AuthTestDataFactory
    @Autowired private lateinit var communityFactory: CommunityTestDataFactory
    @Autowired private lateinit var tutorialsMapper: TutorialsMapper
    @Autowired private lateinit var videosMapper: VideosMapper
    @Autowired @Qualifier("contentJdbcTemplate") private lateinit var contentJdbc: JdbcTemplate

    @Test
    fun relevanceOrdersExactBeforePrefixAndContains() {
        val author = authFactory.createUserWithPassword("gateway_author", "Gateway Author", "gateway_author@test.com", "123456")
        val community = communityFactory.createCommunity("Gateway Search", "gateway-search", author.id!!)
        val contains = seedTutorial(author.id!!, community.id!!, "Learning GatewayKotlin Fast")
        val prefix = seedTutorial(author.id!!, community.id!!, "GatewayKotlin Basics")
        val exact = seedTutorial(author.id!!, community.id!!, "GatewayKotlin")

        val result = dataGateway.query.search(SearchQuery("GatewayKotlin", SearchType.TUTORIAL, SearchSort.RELEVANCE, page = 1, size = 10, viewerUserId = null))

        assertThat(result.total).isGreaterThanOrEqualTo(3)
        assertThat(result.items.map { it.id }.take(3)).containsExactly(exact, prefix, contains)
        assertThat((result.items.first() as TutorialSearchSnapshot).matchedFields).contains("TITLE")
    }

    @Test
    fun allSearchUsesGlobalPaginationAfterMergingTypes() {
        val author = authFactory.createUserWithPassword("merge_author", "MergeXyzz", "merge_author@test.com", "123456")
        val community = communityFactory.createCommunity("MergeXyzz", "merge-xyzz", author.id!!)
        seedTutorial(author.id!!, community.id!!, "MergeXyzz")

        val page1 = dataGateway.query.search(SearchQuery("MergeXyzz", SearchType.ALL, SearchSort.RELEVANCE, page = 1, size = 2, viewerUserId = null))
        val page2 = dataGateway.query.search(SearchQuery("MergeXyzz", SearchType.ALL, SearchSort.RELEVANCE, page = 2, size = 2, viewerUserId = null))

        assertThat(page1.total).isGreaterThanOrEqualTo(3)
        assertThat(page1.items).hasSize(2)
        assertThat(page2.items).isNotEmpty
        assertThat(page1.items.map { it.id to it::class }).doesNotContainAnyElementsOf(page2.items.map { it.id to it::class })
    }

    private fun seedTutorial(authorUserId: Long, communityId: Long, title: String): Long {
        val tutorial = Tutorials(communityId = communityId, authorUserId = authorUserId, title = title, summary = "gateway")
        tutorialsMapper.insert(tutorial)
        val video = Videos(tutorialId = tutorial.id!!, role = "PRIMARY", sortOrder = 0, playbackType = "HLS", status = "READY")
        videosMapper.insert(video)
        tutorialsMapper.updatePrimaryVideo(tutorial.id!!, video.id!!)
        videosMapper.markReady(video.id!!, "/file/public/videos/${video.id}/hls/master.m3u8", "/file/public/videos/${video.id}/poster/cover.jpg", 28433, 1920, 1080, java.time.OffsetDateTime.now())
        contentJdbc.update("UPDATE tutorials SET status = 'PUBLISHED', review_status = 'APPROVED', published_at = CURRENT_TIMESTAMP WHERE id = ?", tutorial.id)
        return tutorial.id!!
    }
}
