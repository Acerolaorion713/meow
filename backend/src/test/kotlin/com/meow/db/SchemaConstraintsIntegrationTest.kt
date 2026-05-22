package com.meow.db

import com.meow.common.util.TestSql
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.jdbc.Sql
import org.springframework.test.context.jdbc.Sql.ExecutionPhase
import java.time.OffsetDateTime

@SpringBootTest
@ActiveProfiles("test")
@Sql(
    scripts = [
        TestSql.IDENTITY_SCHEMA,
        TestSql.CONTENT_SCHEMA,
        TestSql.RECORD_SCHEMA,
        TestSql.IDENTITY_CLEANUP,
        TestSql.CONTENT_CLEANUP,
        TestSql.RECORD_CLEANUP,
    ],
    executionPhase = ExecutionPhase.BEFORE_TEST_METHOD,
)
@Sql(
    scripts = [
        TestSql.RECORD_CLEANUP,
        TestSql.CONTENT_CLEANUP,
        TestSql.IDENTITY_CLEANUP,
    ],
    executionPhase = ExecutionPhase.AFTER_TEST_METHOD,
)
class SchemaConstraintsIntegrationTest {

    @Autowired
    private lateinit var jdbcTemplate: JdbcTemplate

    @Test
    fun shouldEnforceResourcesUrlUnique() {
        val userId = insertUser("u_res_unique")
        insertResource("/file/public/tutorials/1/cover.png", userId)

        assertThrows<DataIntegrityViolationException> {
            insertResource("/file/public/tutorials/1/cover.png", userId)
        }
    }

    @Test
    fun shouldAllowDuplicatedUploadSessionUrlAndResourceId() {
        val userId = insertUser("u_upload_session")
        val resourceId = insertResource("/file/private/videos/100/raw/source.mp4", userId)

        insertUploadSession("sess-1", resourceId, userId, "/file/private/videos/100/raw/source.mp4")
        insertUploadSession("sess-2", resourceId, userId, "/file/private/videos/100/raw/source.mp4")

        val count = jdbcTemplate.queryForObject(
            "SELECT COUNT(1) FROM resource_upload_sessions WHERE resource_id = ? AND url = ?",
            Long::class.java,
            resourceId,
            "/file/private/videos/100/raw/source.mp4",
        )
        assertThat(count).isEqualTo(2)
    }

    @Test
    fun shouldEnforceLikesUniqueUserTutorial() {
        val tutorialId = insertTutorialGraph("u_like")
        jdbcTemplate.update("INSERT INTO likes (user_id, tutorial_id) VALUES (?, ?)", 1L, tutorialId)

        assertThrows<DataIntegrityViolationException> {
            jdbcTemplate.update("INSERT INTO likes (user_id, tutorial_id) VALUES (?, ?)", 1L, tutorialId)
        }
    }

    @Test
    fun shouldEnforceSavesUniqueUserTutorial() {
        val tutorialId = insertTutorialGraph("u_save")
        jdbcTemplate.update("INSERT INTO saves (user_id, tutorial_id) VALUES (?, ?)", 1L, tutorialId)

        assertThrows<DataIntegrityViolationException> {
            jdbcTemplate.update("INSERT INTO saves (user_id, tutorial_id) VALUES (?, ?)", 1L, tutorialId)
        }
    }

    @Test
    fun shouldRejectSelfFollow() {
        assertThrows<DataIntegrityViolationException> {
            jdbcTemplate.update("INSERT INTO user_follows (follower_user_id, target_user_id) VALUES (?, ?)", 9L, 9L)
        }
    }

    @Test
    fun shouldEnforceCommunityFollowUniqueUserCommunity() {
        jdbcTemplate.update("INSERT INTO community_follows (user_id, community_id) VALUES (?, ?)", 7L, 11L)

        assertThrows<DataIntegrityViolationException> {
            jdbcTemplate.update("INSERT INTO community_follows (user_id, community_id) VALUES (?, ?)", 7L, 11L)
        }
    }

    @Test
    fun shouldEnforceProgressPercentRange() {
        assertThrows<DataIntegrityViolationException> {
            jdbcTemplate.update(
                "INSERT INTO user_tutorial_progress (user_id, tutorial_id, progress_percent) VALUES (?, ?, ?)",
                1L,
                2L,
                1.2,
            )
        }
    }

    @Test
    fun shouldEnforceVideoFilePathChecks() {
        val tutorialId = insertTutorialGraph("u_video_path")

        assertThrows<DataIntegrityViolationException> {
            jdbcTemplate.update(
                "INSERT INTO videos (tutorial_id, role, sort_order, source_url, playback_url, poster_url, status) VALUES (?, 'PRIMARY', 2, ?, ?, ?, 'CREATED')",
                tutorialId,
                "https://bad/source.mp4",
                "/file/public/videos/x/hls/master.m3u8",
                "/file/public/videos/x/poster/cover.jpg",
            )
        }
    }

    @Test
    fun shouldEnforceMediaPipelineOutputPrefixEndsWithSlash() {
        val tutorialId = insertTutorialGraph("u_pipeline")
        val videoId = jdbcTemplate.queryForObject(
            "SELECT primary_video_id FROM tutorials WHERE id = ?",
            Long::class.java,
            tutorialId,
        )!!

        assertThrows<DataIntegrityViolationException> {
            jdbcTemplate.update(
                "INSERT INTO media_pipelines (pipeline_id, tutorial_id, video_id, source_url, output_prefix_url, status, submitted_by) VALUES (?, ?, ?, ?, ?, 'CREATED', ?)",
                "pipe-bad",
                tutorialId,
                videoId,
                "/file/private/videos/$videoId/raw/source.mp4",
                "/file/public/videos/$videoId",
                100L,
            )
        }
    }

    @Test
    fun commentsShouldOnlyContainTutorialTargetColumns() {
        val cols = jdbcTemplate.queryForList(
            "SELECT column_name FROM information_schema.columns WHERE table_name = 'comments'",
            String::class.java,
        )
        assertThat(cols).contains("tutorial_id")
        assertThat(cols).doesNotContain("target_type", "target_id")
    }

    @Test
    fun shouldNotCreateDeprecatedTables() {
        val deprecatedTables = listOf(
            "tutorial_steps",
            "tutorial_step_blocks",
            "step_video_segments",
            "step_anchors",
            "subtitle_segments",
            "tutorial_stats",
            "tags",
            "categories",
            "tutorial_tags",
            "watch_history",
            "user_step_progress",
            "user_notes",
        )
        deprecatedTables.forEach { tableName ->
            val count = jdbcTemplate.queryForObject(
                "SELECT COUNT(1) FROM information_schema.tables WHERE table_name = ?",
                Long::class.java,
                tableName,
            )
            assertThat(count).isEqualTo(0)
        }
    }

    private fun insertUser(username: String): Long {
        jdbcTemplate.update(
            "INSERT INTO users (username, nickname, email, role, status, level) VALUES (?, ?, ?, 'USER', 'ACTIVE', 1)",
            username,
            username,
            "$username@example.com",
        )
        return jdbcTemplate.queryForObject("SELECT id FROM users WHERE username = ?", Long::class.java, username)!!
    }

    private fun insertTutorialGraph(username: String): Long {
        val authorId = insertUser(username)
        jdbcTemplate.update(
            "INSERT INTO communities (name, slug, status, created_by) VALUES (?, ?, 'ACTIVE', ?)",
            "community_$username",
            "community-$username",
            authorId,
        )
        val communityId = jdbcTemplate.queryForObject(
            "SELECT id FROM communities WHERE slug = ?",
            Long::class.java,
            "community-$username",
        )!!

        jdbcTemplate.update(
            "INSERT INTO tutorials (community_id, author_user_id, title, status, review_status) VALUES (?, ?, ?, 'DRAFT', 'DRAFT')",
            communityId,
            authorId,
            "tutorial_$username",
        )
        val tutorialId = jdbcTemplate.queryForObject(
            "SELECT id FROM tutorials WHERE title = ?",
            Long::class.java,
            "tutorial_$username",
        )!!

        jdbcTemplate.update(
            "INSERT INTO videos (tutorial_id, role, sort_order, source_url, status) VALUES (?, 'PRIMARY', 0, ?, 'CREATED')",
            tutorialId,
            "/file/private/videos/$tutorialId/raw/source.mp4",
        )
        val videoId = jdbcTemplate.queryForObject(
            "SELECT id FROM videos WHERE tutorial_id = ? AND sort_order = 0",
            Long::class.java,
            tutorialId,
        )!!
        jdbcTemplate.update(
            "UPDATE tutorials SET primary_video_id = ?, primary_video_updated_at = ? WHERE id = ?",
            videoId,
            OffsetDateTime.now(),
            tutorialId,
        )
        return tutorialId
    }

    private fun insertResource(url: String, userId: Long): Long {
        jdbcTemplate.update(
            "INSERT INTO resources (url, resource_type, owner_type, owner_id, file_name, content_type, size_bytes, sha256, visibility, status, created_by) VALUES (?, 'VIDEO', 'VIDEO', 100, 'source.mp4', 'video/mp4', 12, 'abc', 'PRIVATE', 'READY', ?)",
            url,
            userId,
        )
        return jdbcTemplate.queryForObject("SELECT id FROM resources WHERE url = ?", Long::class.java, url)!!
    }

    private fun insertUploadSession(id: String, resourceId: Long, userId: Long, url: String) {
        jdbcTemplate.update(
            "INSERT INTO resource_upload_sessions (id, resource_id, user_id, resource_type, owner_type, owner_id, purpose, url, status, expires_at) VALUES (?, ?, ?, 'VIDEO', 'VIDEO', 100, 'upload_source_video', ?, 'CREATED', CURRENT_TIMESTAMP)",
            id,
            resourceId,
            userId,
            url,
        )
    }
}
