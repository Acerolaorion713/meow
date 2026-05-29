package com.meow.p0

import com.fasterxml.jackson.databind.ObjectMapper
import com.meow.auth.entity.User
import com.meow.auth.fixture.AuthTestDataFactory
import com.meow.common.support.TestTokenHelper
import com.meow.community.fixture.CommunityTestDataFactory
import com.meow.content.entity.Tutorials
import com.meow.content.entity.Videos
import com.meow.credential.dto.IssueResourceCredentialRequest
import com.meow.credential.dto.SignedCredentialResponse
import com.meow.credential.service.CredentialService
import com.meow.gateway.internal.mapper.content.TutorialsMapper
import com.meow.gateway.internal.mapper.content.VideosMapper
import com.meow.resource.dto.StorageObjectHead
import com.meow.resource.service.StorageHeadClient
import java.time.Instant
import java.time.OffsetDateTime
import java.util.concurrent.Callable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.anyString
import org.mockito.Mockito.`when`
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.boot.test.mock.mockito.MockBean
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get

const val P0_SHA = "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb"

abstract class P0ApiLoadTestSupport {
    @Autowired protected lateinit var mockMvc: MockMvc
    @Autowired protected lateinit var objectMapper: ObjectMapper
    @Autowired protected lateinit var tokenHelper: TestTokenHelper
    @Autowired protected lateinit var authFactory: AuthTestDataFactory
    @Autowired protected lateinit var communityFactory: CommunityTestDataFactory
    @Autowired protected lateinit var tutorialsMapper: TutorialsMapper
    @Autowired protected lateinit var videosMapper: VideosMapper
    @Autowired @Qualifier("identityJdbcTemplate") protected lateinit var identityJdbc: JdbcTemplate
    @Autowired @Qualifier("contentJdbcTemplate") protected lateinit var contentJdbc: JdbcTemplate
    @Autowired @Qualifier("recordJdbcTemplate") protected lateinit var recordJdbc: JdbcTemplate

    @MockBean protected lateinit var credentialService: CredentialService
    @MockBean protected lateinit var storageHeadClient: StorageHeadClient

    protected fun configureP0Mocks() {
        `when`(credentialService.issueResourceCredential(anyCredentialRequest()))
            .thenReturn(SignedCredentialResponse("write-token", Instant.now().plusSeconds(900).epochSecond, "test-key"))
        `when`(storageHeadClient.head(anyString()))
            .thenReturn(StorageObjectHead(10, P0_SHA, "application/octet-stream"))
    }

    protected fun bearer(user: User): String = tokenHelper.bearer(tokenHelper.createAccessToken(user, 3600))

    protected fun seedUser(prefix: String): User {
        val unique = "${prefix}_${System.nanoTime()}"
        return authFactory.createUserWithPassword(unique, unique.replace('_', ' '), "$unique@test.com", "123456")
    }

    protected fun seedTutorial(author: User = seedUser("p0_author"), title: String = "P0 Tutorial ${System.nanoTime()}", summary: String = "P0 Summary ${System.nanoTime()}"): TutorialSeed {
        val community = communityFactory.createCommunity("P0 ${System.nanoTime()}", "p0-${System.nanoTime()}", author.id!!)
        val tutorial = Tutorials(communityId = community.id!!, authorUserId = author.id!!, title = title, summary = summary)
        tutorialsMapper.insert(tutorial)
        val video = Videos(tutorialId = tutorial.id!!, role = "PRIMARY", sortOrder = 0, playbackType = "HLS", status = "READY")
        videosMapper.insert(video)
        tutorialsMapper.updatePrimaryVideo(tutorial.id!!, video.id!!)
        val videoId = video.id!!
        val coverUrl = "/file/public/tutorials/${tutorial.id}/cover.jpg"
        val sourceUrl = "/file/public/tutorials/${tutorial.id}/source/tutorial.md"
        val playbackUrl = "/file/public/videos/$videoId/hls/master.m3u8"
        val posterUrl = "/file/public/videos/$videoId/poster/cover.jpg"
        val avatarUrl = "/file/public/avatars/${author.id}/avatar.png"
        insertResource(coverUrl, "IMAGE", "TUTORIAL", tutorial.id!!, "PUBLIC", author.id!!, "image/jpeg", 10, "cover.jpg")
        insertResource(sourceUrl, "TUTORIAL_SOURCE", "TUTORIAL", tutorial.id!!, "PUBLIC", author.id!!, "text/markdown", 20, "tutorial.md")
        insertResource(playbackUrl, "HLS_PLAYLIST", "VIDEO", videoId, "PUBLIC", author.id!!, "application/vnd.apple.mpegurl", 30, "master.m3u8")
        insertResource(posterUrl, "IMAGE", "VIDEO", videoId, "PUBLIC", author.id!!, "image/jpeg", 10, "poster.jpg")
        insertResource(avatarUrl, "AVATAR", "USER", author.id!!, "PUBLIC", author.id!!, "image/png", 10, "avatar.png")
        identityJdbc.update("UPDATE users SET avatar_url = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?", avatarUrl, author.id)
        contentJdbc.update(
            "UPDATE tutorials SET cover_url = ?, source_url = ?, public_source_url = ?, status = 'PUBLISHED', review_status = 'APPROVED', published_at = CURRENT_TIMESTAMP, updated_at = CURRENT_TIMESTAMP WHERE id = ?",
            coverUrl,
            sourceUrl,
            sourceUrl,
            tutorial.id,
        )
        contentJdbc.update(
            "UPDATE videos SET playback_url = ?, poster_url = ?, duration_ms = 120000, width = 1920, height = 1080, status = 'READY', media_completed_at = CURRENT_TIMESTAMP, updated_at = CURRENT_TIMESTAMP WHERE id = ?",
            playbackUrl,
            posterUrl,
            videoId,
        )
        contentJdbc.update(
            "INSERT INTO video_tracks (video_id, language, label, kind, is_default, vtt_url, status) VALUES (?, 'en', 'English', 'SUBTITLE', TRUE, ?, 'READY')",
            videoId,
            "/file/public/videos/$videoId/subtitles/en.vtt",
        )
        return TutorialSeed(author, community.id!!, tutorial.id!!, videoId, coverUrl, sourceUrl, playbackUrl)
    }

    protected fun seedEngagement(tutorial: TutorialSeed, viewer: User, otherUsers: Int = 4) {
        recordJdbc.update("INSERT INTO likes (user_id, tutorial_id) VALUES (?, ?)", viewer.id, tutorial.tutorialId)
        recordJdbc.update("INSERT INTO saves (user_id, tutorial_id) VALUES (?, ?)", viewer.id, tutorial.tutorialId)
        val existingFollow = recordJdbc.queryForObject(
            "SELECT COUNT(1) FROM user_follows WHERE follower_user_id = ? AND target_user_id = ?",
            Long::class.java,
            viewer.id,
            tutorial.author.id,
        ) ?: 0L
        if (existingFollow == 0L) {
            recordJdbc.update("INSERT INTO user_follows (follower_user_id, target_user_id) VALUES (?, ?)", viewer.id, tutorial.author.id)
        }
        repeat(otherUsers) { index ->
            val user = seedUser("p0_eng_$index")
            recordJdbc.update("INSERT INTO likes (user_id, tutorial_id) VALUES (?, ?)", user.id, tutorial.tutorialId)
            if (index % 2 == 0) {
                recordJdbc.update("INSERT INTO saves (user_id, tutorial_id) VALUES (?, ?)", user.id, tutorial.tutorialId)
            }
            contentJdbc.update(
                "INSERT INTO comments (tutorial_id, author_user_id, content, status) VALUES (?, ?, ?, 'NORMAL')",
                tutorial.tutorialId,
                user.id,
                "comment $index",
            )
        }
        recordJdbc.update(
            "INSERT INTO user_tutorial_progress (user_id, tutorial_id, last_position_ms, progress_percent, current_step_index, first_viewed_at, last_viewed_at, status) VALUES (?, ?, 42000, 0.42, 3, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'IN_PROGRESS')",
            viewer.id,
            tutorial.tutorialId,
        )
    }

    protected fun perform(request: MockHttpServletRequestBuilder): MvcResult = mockMvc.perform(request).andReturn()

    protected fun jsonRequest(builder: MockHttpServletRequestBuilder, body: String): MockHttpServletRequestBuilder =
        builder.contentType(MediaType.APPLICATION_JSON).content(body)

    protected fun runConcurrent(requests: Int, concurrency: Int, action: (Int) -> MvcResult): List<CallResult> {
        val pool = Executors.newFixedThreadPool(concurrency)
        val start = CountDownLatch(1)
        val tasks = (0 until requests).map { index ->
            Callable {
                start.await()
                val started = System.nanoTime()
                try {
                    val result = action(index)
                    CallResult(result.response.status, result.response.contentAsString, null, System.nanoTime() - started)
                } catch (ex: Throwable) {
                    CallResult(0, "", ex, System.nanoTime() - started)
                }
            }
        }
        val futures = tasks.map { pool.submit(it) }
        start.countDown()
        val results = futures.map { it.get(60, TimeUnit.SECONDS) }
        pool.shutdown()
        if (!pool.awaitTermination(10, TimeUnit.SECONDS)) {
            pool.shutdownNow()
        }
        return results
    }

    protected fun measure(name: String, iterations: Int, action: (Int) -> MvcResult): MetricSummary {
        val durations = mutableListOf<Long>()
        var errors = 0
        val started = System.nanoTime()
        repeat(iterations) { index ->
            val callStarted = System.nanoTime()
            val result = action(index)
            durations += System.nanoTime() - callStarted
            if (result.response.status !in 200..299) errors += 1
        }
        val elapsed = System.nanoTime() - started
        val summary = MetricSummary.from(name, durations, elapsed, errors)
        println(summary.format())
        return summary
    }

    protected fun assertNoServerErrors(results: List<CallResult>) {
        val thrown = results.filter { it.error != null }
        check(thrown.isEmpty()) { "Unexpected thrown errors: ${thrown.map { "${it.error?.javaClass?.name}:${it.error?.message}" }.take(5)}" }
        val serverErrors = results.filter { it.status >= 500 || it.status == 0 }
        check(serverErrors.isEmpty()) { "Unexpected 5xx/empty responses: ${serverErrors.map { it.status to it.body.take(120) }.take(5)}" }
    }

    protected fun countRows(sql: String, vararg args: Any?): Long =
        recordJdbc.queryForObject(sql, Long::class.java, *args) ?: 0L

    private fun insertResource(url: String, type: String, ownerType: String, ownerId: Long, visibility: String, createdBy: Long, contentType: String, sizeBytes: Long, fileName: String) {
        val existing = contentJdbc.queryForObject("SELECT COUNT(1) FROM resources WHERE url = ?", Long::class.java, url) ?: 0L
        if (existing > 0) {
            return
        }
        contentJdbc.update(
            "INSERT INTO resources (url, resource_type, owner_type, owner_id, file_name, content_type, size_bytes, sha256, visibility, status, created_by) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'READY', ?)",
            url,
            type,
            ownerType,
            ownerId,
            fileName,
            contentType,
            sizeBytes,
            P0_SHA,
            visibility,
            createdBy,
        )
    }

    private fun anyCredentialRequest(): IssueResourceCredentialRequest =
        any(IssueResourceCredentialRequest::class.java)
            ?: IssueResourceCredentialRequest("oss:PutObject", "public", "dummy", "1", "upload_tutorial_source")
}

data class TutorialSeed(
    val author: User,
    val communityId: Long,
    val tutorialId: Long,
    val videoId: Long,
    val coverUrl: String,
    val sourceUrl: String,
    val playbackUrl: String,
)

data class CallResult(
    val status: Int,
    val body: String,
    val error: Throwable?,
    val elapsedNanos: Long,
)

data class MetricSummary(
    val name: String,
    val count: Int,
    val avgMs: Double,
    val p50Ms: Double,
    val p95Ms: Double,
    val p99Ms: Double,
    val maxMs: Double,
    val throughputPerSecond: Double,
    val errors: Int,
) {
    fun format(): String = "P0_METRIC name=$name count=$count avg=${"%.2f".format(avgMs)}ms p50=${"%.2f".format(p50Ms)}ms p95=${"%.2f".format(p95Ms)}ms p99=${"%.2f".format(p99Ms)}ms max=${"%.2f".format(maxMs)}ms throughput=${"%.2f".format(throughputPerSecond)}/s errors=$errors"

    companion object {
        fun from(name: String, durationsNanos: List<Long>, elapsedNanos: Long, errors: Int): MetricSummary {
            val sorted = durationsNanos.sorted()
            fun percentile(p: Double): Double {
                if (sorted.isEmpty()) return 0.0
                val index = ((sorted.size - 1) * p).toInt().coerceIn(0, sorted.lastIndex)
                return sorted[index] / 1_000_000.0
            }
            val avg = if (sorted.isEmpty()) 0.0 else sorted.average() / 1_000_000.0
            val throughput = if (elapsedNanos == 0L) 0.0 else sorted.size / (elapsedNanos / 1_000_000_000.0)
            return MetricSummary(name, sorted.size, avg, percentile(0.50), percentile(0.95), percentile(0.99), percentile(1.0), throughput, errors)
        }
    }
}
