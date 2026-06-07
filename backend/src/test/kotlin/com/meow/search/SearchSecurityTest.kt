package com.meow.search

import com.meow.auth.fixture.AuthTestDataFactory
import com.meow.common.support.TestTokenHelper
import com.meow.common.util.TestSql
import com.meow.community.fixture.CommunityTestDataFactory
import com.meow.content.entity.Tutorials
import com.meow.content.entity.Videos
import com.meow.gateway.internal.mapper.content.TutorialsMapper
import com.meow.gateway.internal.mapper.content.VideosMapper
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.jdbc.Sql
import org.springframework.test.context.jdbc.Sql.ExecutionPhase
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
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
class SearchSecurityTest {
    @Autowired private lateinit var mockMvc: MockMvc
    @Autowired private lateinit var authFactory: AuthTestDataFactory
    @Autowired private lateinit var communityFactory: CommunityTestDataFactory
    @Autowired private lateinit var tutorialsMapper: TutorialsMapper
    @Autowired private lateinit var videosMapper: VideosMapper
    @Autowired private lateinit var tokenHelper: TestTokenHelper
    @Autowired @Qualifier("contentJdbcTemplate") private lateinit var contentJdbc: JdbcTemplate
    @Autowired @Qualifier("recordJdbcTemplate") private lateinit var recordJdbc: JdbcTemplate

    @Test
    fun permitsAnonymousSearchButRejectsInvalidToken() {
        val author = authFactory.createUserWithPassword("security_author", "Security Author", "security_author@test.com", "123456")
        val community = communityFactory.createCommunity("Security Community", "security-community", author.id!!)
        seedTutorial(author.id!!, community.id!!, "Security Search")

        mockMvc.perform(get("/api/search").param("q", "Security").param("type", "TUTORIAL"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.items[0].tutorial.viewerState").doesNotExist())

        mockMvc.perform(get("/api/search").header("Authorization", "Bearer invalid").param("q", "Security").param("type", "TUTORIAL"))
            .andExpect(status().isUnauthorized)
    }

    @Test
    fun validTokenAddsViewerState() {
        val author = authFactory.createUserWithPassword("state_author", "State Author", "state_author@test.com", "123456")
        val viewer = authFactory.createUserWithPassword("state_viewer", "State Viewer", "state_viewer@test.com", "123456")
        val community = communityFactory.createCommunity("State Community", "state-community", author.id!!)
        val tutorialId = seedTutorial(author.id!!, community.id!!, "State Search")
        recordJdbc.update("INSERT INTO likes (user_id, tutorial_id) VALUES (?, ?)", viewer.id, tutorialId)

        mockMvc.perform(
            get("/api/search")
                .header("Authorization", tokenHelper.bearer(tokenHelper.createAccessToken(viewer, 3600)))
                .param("q", "State")
                .param("type", "TUTORIAL"),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.items[0].tutorial.viewerState.liked").value(true))
            .andExpect(jsonPath("$.data.items[0].tutorial.viewerState.saved").value(false))
    }

    private fun seedTutorial(authorUserId: Long, communityId: Long, title: String): Long {
        val tutorial = Tutorials(communityId = communityId, authorUserId = authorUserId, title = title, summary = "security")
        tutorialsMapper.insert(tutorial)
        val video = Videos(tutorialId = tutorial.id!!, role = "PRIMARY", sortOrder = 0, playbackType = "HLS", status = "READY")
        videosMapper.insert(video)
        tutorialsMapper.updatePrimaryVideo(tutorial.id!!, video.id!!)
        videosMapper.markReady(video.id!!, "/file/public/videos/${video.id}/hls/master.m3u8", "/file/public/videos/${video.id}/poster/cover.jpg", 28433, 1920, 1080, java.time.OffsetDateTime.now())
        contentJdbc.update("UPDATE tutorials SET status = 'PUBLISHED', review_status = 'APPROVED', published_at = CURRENT_TIMESTAMP WHERE id = ?", tutorial.id)
        return tutorial.id!!
    }
}
