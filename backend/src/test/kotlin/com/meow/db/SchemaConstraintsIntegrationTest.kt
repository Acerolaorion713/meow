package com.meow.db

import com.meow.common.util.TestSql
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.jdbc.Sql
import org.springframework.test.context.jdbc.Sql.ExecutionPhase
import org.springframework.test.context.jdbc.SqlConfig

@SpringBootTest
@ActiveProfiles("test")
@Sql(scripts = [TestSql.IDENTITY_SCHEMA, TestSql.IDENTITY_CLEANUP], executionPhase = ExecutionPhase.BEFORE_TEST_METHOD)
@Sql(scripts = [TestSql.IDENTITY_CLEANUP], executionPhase = ExecutionPhase.AFTER_TEST_METHOD)
@Sql(
    scripts = [TestSql.CONTENT_SCHEMA, TestSql.CONTENT_CLEANUP],
    executionPhase = ExecutionPhase.BEFORE_TEST_METHOD,
    config = SqlConfig(dataSource = "contentDataSource", transactionManager = "contentTransactionManager"),
)
@Sql(
    scripts = [TestSql.CONTENT_CLEANUP],
    executionPhase = ExecutionPhase.AFTER_TEST_METHOD,
    config = SqlConfig(dataSource = "contentDataSource", transactionManager = "contentTransactionManager"),
)
@Sql(
    scripts = [TestSql.RECORD_SCHEMA, TestSql.RECORD_CLEANUP],
    executionPhase = ExecutionPhase.BEFORE_TEST_METHOD,
    config = SqlConfig(dataSource = "recordDataSource", transactionManager = "recordTransactionManager"),
)
@Sql(
    scripts = [TestSql.RECORD_CLEANUP],
    executionPhase = ExecutionPhase.AFTER_TEST_METHOD,
    config = SqlConfig(dataSource = "recordDataSource", transactionManager = "recordTransactionManager"),
)
class SchemaConstraintsIntegrationTest {

    @Autowired
    @Qualifier("contentJdbcTemplate")
    private lateinit var contentJdbcTemplate: JdbcTemplate

    @Autowired
    @Qualifier("recordJdbcTemplate")
    private lateinit var recordJdbcTemplate: JdbcTemplate

    @Test
    fun shouldEnforceResourcesUrlUnique() {
        insertResource("/file/public/tutorials/1/cover.png")
        assertThrows<DataIntegrityViolationException> { insertResource("/file/public/tutorials/1/cover.png") }
    }

    @Test
    fun shouldEnforceResourcesUrlPathPattern() {
        assertThrows<DataIntegrityViolationException> { insertResource("https://cdn.example.com/cover.png") }
    }

    @Test
    fun shouldAllowDuplicatedUploadSessionUrlAndResourceId() {
        val resourceId = insertResource("/file/private/videos/100/raw/source.mp4")
        insertUploadSession("sess-1", resourceId, "/file/private/videos/100/raw/source.mp4")
        insertUploadSession("sess-2", resourceId, "/file/private/videos/100/raw/source.mp4")
        val count = contentJdbcTemplate.queryForObject(
            "SELECT COUNT(1) FROM resource_upload_sessions WHERE resource_id = ? AND url = ?",
            Long::class.java,
            resourceId,
            "/file/private/videos/100/raw/source.mp4",
        )
        assertThat(count).isEqualTo(2)
    }

    @Test
    fun shouldEnforceUploadSessionIdUnique() {
        val resourceId = insertResource("/file/private/videos/300/raw/source.mp4")
        insertUploadSession("sess-dup", resourceId, "/file/private/videos/300/raw/source.mp4")
        assertThrows<DataIntegrityViolationException> {
            insertUploadSession("sess-dup", resourceId, "/file/private/videos/300/raw/source.mp4")
        }
    }

    @Test
    fun shouldEnforceUploadSessionCombinationRules() {
        assertThrows<DataIntegrityViolationException> {
            contentJdbcTemplate.update(
                "INSERT INTO resource_upload_sessions (id, user_id, resource_type, owner_type, owner_id, purpose, url, status, expires_at) VALUES (?, 1, 'VIDEO', 'TUTORIAL', 100, 'upload_cover', ?, 'CREATED', CURRENT_TIMESTAMP)",
                "sess-invalid-combo",
                "/file/private/tutorials/100/source.mp4",
            )
        }
    }

    @Test
    fun shouldEnforceLikesUniqueUserTutorial() {
        recordJdbcTemplate.update("INSERT INTO likes (user_id, tutorial_id) VALUES (?, ?)", 1L, 10L)
        assertThrows<DataIntegrityViolationException> {
            recordJdbcTemplate.update("INSERT INTO likes (user_id, tutorial_id) VALUES (?, ?)", 1L, 10L)
        }
    }

    @Test
    fun shouldEnforceSavesUniqueUserTutorial() {
        recordJdbcTemplate.update("INSERT INTO saves (user_id, tutorial_id) VALUES (?, ?)", 1L, 10L)
        assertThrows<DataIntegrityViolationException> {
            recordJdbcTemplate.update("INSERT INTO saves (user_id, tutorial_id) VALUES (?, ?)", 1L, 10L)
        }
    }

    @Test
    fun shouldRejectSelfFollow() {
        assertThrows<DataIntegrityViolationException> {
            recordJdbcTemplate.update("INSERT INTO user_follows (follower_user_id, target_user_id) VALUES (?, ?)", 9L, 9L)
        }
    }

    @Test
    fun shouldEnforceCommunityFollowUniqueUserCommunity() {
        recordJdbcTemplate.update("INSERT INTO community_follows (user_id, community_id) VALUES (?, ?)", 7L, 11L)
        assertThrows<DataIntegrityViolationException> {
            recordJdbcTemplate.update("INSERT INTO community_follows (user_id, community_id) VALUES (?, ?)", 7L, 11L)
        }
    }

    @Test
    fun shouldEnforceProgressPercentRange() {
        assertThrows<DataIntegrityViolationException> {
            recordJdbcTemplate.update(
                "INSERT INTO user_tutorial_progress (user_id, tutorial_id, progress_percent) VALUES (?, ?, ?)",
                1L,
                2L,
                1.2,
            )
        }
    }

    @Test
    fun shouldEnforceNotesUniqueUserTutorial() {
        recordJdbcTemplate.update(
            "INSERT INTO user_notes (user_id, tutorial_id, content, content_type) VALUES (?, ?, ?, ?)",
            1L,
            2L,
            "hello",
            "MARKDOWN",
        )
        assertThrows<DataIntegrityViolationException> {
            recordJdbcTemplate.update(
                "INSERT INTO user_notes (user_id, tutorial_id, content, content_type) VALUES (?, ?, ?, ?)",
                1L,
                2L,
                "world",
                "MARKDOWN",
            )
        }
    }

    @Test
    fun shouldEnforceVideoFilePathChecks() {
        val tutorialId = insertTutorialGraph()
        assertThrows<DataIntegrityViolationException> {
            contentJdbcTemplate.update(
                "INSERT INTO videos (tutorial_id, role, sort_order, source_url, playback_url, poster_url, status) VALUES (?, 'PRIMARY', 2, ?, ?, ?, 'CREATED')",
                tutorialId,
                "https://bad/source.mp4",
                "/file/public/videos/x/hls/master.m3u8",
                "/file/public/videos/x/poster/cover.jpg",
            )
        }
    }

    @Test
    fun shouldEnforceVideoDurationNonNegative() {
        val tutorialId = insertTutorialGraph()
        assertThrows<DataIntegrityViolationException> {
            contentJdbcTemplate.update(
                "INSERT INTO videos (tutorial_id, role, sort_order, source_url, duration_ms, status) VALUES (?, 'CHAPTER', 3, ?, -1, 'CREATED')",
                tutorialId,
                "/file/private/videos/negative/raw/source.mp4",
            )
        }
    }

    @Test
    fun shouldEnforceVideoTracksUniqueVideoLanguageKind() {
        val tutorialId = insertTutorialGraph()
        val videoId = contentJdbcTemplate.queryForObject(
            "SELECT primary_video_id FROM tutorials WHERE id = ?",
            Long::class.java,
            tutorialId,
        )!!
        contentJdbcTemplate.update(
            "INSERT INTO video_tracks (video_id, language, kind, status) VALUES (?, 'zh', 'SUBTITLE', 'CREATED')",
            videoId,
        )
        assertThrows<DataIntegrityViolationException> {
            contentJdbcTemplate.update(
                "INSERT INTO video_tracks (video_id, language, kind, status) VALUES (?, 'zh', 'SUBTITLE', 'CREATED')",
                videoId,
            )
        }
    }

    @Test
    fun shouldEnforceMediaPipelineOutputPrefixEndsWithSlash() {
        val tutorialId = insertTutorialGraph()
        val videoId = contentJdbcTemplate.queryForObject(
            "SELECT primary_video_id FROM tutorials WHERE id = ?",
            Long::class.java,
            tutorialId,
        )!!
        assertThrows<DataIntegrityViolationException> {
            contentJdbcTemplate.update(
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
    fun shouldAllowMediaPipelinePrefixWithTrailingSlash() {
        val tutorialId = insertTutorialGraph()
        val videoId = contentJdbcTemplate.queryForObject(
            "SELECT primary_video_id FROM tutorials WHERE id = ?",
            Long::class.java,
            tutorialId,
        )!!
        val changed = contentJdbcTemplate.update(
            "INSERT INTO media_pipelines (pipeline_id, tutorial_id, video_id, source_url, output_prefix_url, status, submitted_by) VALUES (?, ?, ?, ?, ?, 'CREATED', ?)",
            "pipe-ok-prefix",
            tutorialId,
            videoId,
            "/file/private/videos/$videoId/raw/source.mp4",
            "/file/public/videos/$videoId/",
            100L,
        )
        assertThat(changed).isEqualTo(1)
    }

    @Test
    fun shouldEnforceSingleActiveMediaPipelinePerVideo() {
        assumeTrue(isPostgreSqlContentDb(), "Partial unique index is enforced on PostgreSQL only")
        val tutorialId = insertTutorialGraph()
        val videoId = contentJdbcTemplate.queryForObject(
            "SELECT primary_video_id FROM tutorials WHERE id = ?",
            Long::class.java,
            tutorialId,
        )!!
        contentJdbcTemplate.update(
            "INSERT INTO media_pipelines (pipeline_id, tutorial_id, video_id, source_url, output_prefix_url, status, submitted_by) VALUES (?, ?, ?, ?, ?, 'CREATED', ?)",
            "pipe-active-1",
            tutorialId,
            videoId,
            "/file/private/videos/$videoId/raw/source.mp4",
            "/file/public/videos/$videoId/",
            100L,
        )
        assertThrows<DataIntegrityViolationException> {
            contentJdbcTemplate.update(
                "INSERT INTO media_pipelines (pipeline_id, tutorial_id, video_id, source_url, output_prefix_url, status, submitted_by) VALUES (?, ?, ?, ?, ?, 'RUNNING', ?)",
                "pipe-active-2",
                tutorialId,
                videoId,
                "/file/private/videos/$videoId/raw/source.mp4",
                "/file/public/videos/$videoId/",
                100L,
            )
        }
    }

    @Test
    fun shouldAllowNewPipelineAfterTerminalStatus() {
        assumeTrue(isPostgreSqlContentDb(), "Partial unique index is enforced on PostgreSQL only")
        val tutorialId = insertTutorialGraph()
        val videoId = contentJdbcTemplate.queryForObject(
            "SELECT primary_video_id FROM tutorials WHERE id = ?",
            Long::class.java,
            tutorialId,
        )!!
        contentJdbcTemplate.update(
            "INSERT INTO media_pipelines (pipeline_id, tutorial_id, video_id, source_url, output_prefix_url, status, submitted_by) VALUES (?, ?, ?, ?, ?, 'FAILED', ?)",
            "pipe-failed",
            tutorialId,
            videoId,
            "/file/private/videos/$videoId/raw/source.mp4",
            "/file/public/videos/$videoId/",
            100L,
        )
        val changed = contentJdbcTemplate.update(
            "INSERT INTO media_pipelines (pipeline_id, tutorial_id, video_id, source_url, output_prefix_url, status, submitted_by) VALUES (?, ?, ?, ?, ?, 'CREATED', ?)",
            "pipe-after-failed",
            tutorialId,
            videoId,
            "/file/private/videos/$videoId/raw/source.mp4",
            "/file/public/videos/$videoId/",
            100L,
        )
        assertThat(changed).isEqualTo(1)
    }

    @Test
    fun commentsShouldOnlyContainTutorialTargetColumns() {
        val cols = contentJdbcTemplate.queryForList(
            "SELECT column_name FROM information_schema.columns WHERE table_name = 'comments'",
            String::class.java,
        )
        assertThat(cols).contains("tutorial_id")
        assertThat(cols).doesNotContain("target_type", "target_id")
    }

    @Test
    fun shouldNotCreateDeprecatedTables() {
        val deprecatedTables = listOf(
            "tutorial_steps", "tutorial_step_blocks", "step_video_segments", "step_anchors", "subtitle_segments",
            "tutorial_stats", "tags", "categories", "tutorial_tags", "watch_history", "user_step_progress",
        )
        deprecatedTables.forEach { tableName ->
            val contentCount = contentJdbcTemplate.queryForObject(
                "SELECT COUNT(1) FROM information_schema.tables WHERE table_name = ?",
                Long::class.java,
                tableName,
            )
            val recordCount = recordJdbcTemplate.queryForObject(
                "SELECT COUNT(1) FROM information_schema.tables WHERE table_name = ?",
                Long::class.java,
                tableName,
            )
            assertThat(contentCount).isEqualTo(0)
            assertThat(recordCount).isEqualTo(0)
        }
    }

    private fun insertTutorialGraph(): Long {
        contentJdbcTemplate.update(
            "INSERT INTO communities (name, slug, status, created_by) VALUES ('community_u', 'community-u', 'ACTIVE', 1)",
        )
        val communityId = contentJdbcTemplate.queryForObject(
            "SELECT id FROM communities WHERE slug = 'community-u'",
            Long::class.java,
        )!!
        contentJdbcTemplate.update(
            "INSERT INTO tutorials (community_id, author_user_id, title, status, review_status) VALUES (?, 1, 'tutorial_u', 'DRAFT', 'DRAFT')",
            communityId,
        )
        val tutorialId = contentJdbcTemplate.queryForObject(
            "SELECT id FROM tutorials WHERE title = 'tutorial_u'",
            Long::class.java,
        )!!
        contentJdbcTemplate.update(
            "INSERT INTO videos (tutorial_id, role, sort_order, source_url, status) VALUES (?, 'PRIMARY', 0, ?, 'CREATED')",
            tutorialId,
            "/file/private/videos/$tutorialId/raw/source.mp4",
        )
        val videoId = contentJdbcTemplate.queryForObject(
            "SELECT id FROM videos WHERE tutorial_id = ? AND sort_order = 0",
            Long::class.java,
            tutorialId,
        )!!
        contentJdbcTemplate.update("UPDATE tutorials SET primary_video_id = ? WHERE id = ?", videoId, tutorialId)
        return tutorialId
    }

    private fun insertResource(url: String): Long {
        contentJdbcTemplate.update(
            "INSERT INTO resources (url, resource_type, owner_type, owner_id, file_name, content_type, size_bytes, sha256, visibility, status, created_by) VALUES (?, 'VIDEO', 'VIDEO', 100, 'source.mp4', 'video/mp4', 12, 'abc', 'PRIVATE', 'READY', 1)",
            url,
        )
        return contentJdbcTemplate.queryForObject("SELECT id FROM resources WHERE url = ?", Long::class.java, url)!!
    }

    private fun insertUploadSession(id: String, resourceId: Long, url: String) {
        contentJdbcTemplate.update(
            "INSERT INTO resource_upload_sessions (id, resource_id, user_id, resource_type, owner_type, owner_id, purpose, url, status, expires_at) VALUES (?, ?, 1, 'VIDEO', 'VIDEO', 100, 'upload_source_video', ?, 'CREATED', CURRENT_TIMESTAMP)",
            id,
            resourceId,
            url,
        )
    }

    private fun isPostgreSqlContentDb(): Boolean =
        contentJdbcTemplate.dataSource?.connection?.use { connection ->
            connection.metaData.databaseProductName.contains("PostgreSQL", ignoreCase = true)
        } ?: false
}
