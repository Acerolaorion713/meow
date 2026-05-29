package com.meow.tutorial.stress

import com.meow.common.exception.ApiErrorCodes
import com.meow.common.util.TestSql
import com.meow.p0.P0ApiLoadTestSupport
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.jdbc.Sql
import org.springframework.test.context.jdbc.Sql.ExecutionPhase
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post

@Tag("stress")
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Sql(
    scripts = [TestSql.IDENTITY_SCHEMA, TestSql.CONTENT_SCHEMA, TestSql.RECORD_SCHEMA, TestSql.STORAGE_SCHEMA, TestSql.IDENTITY_CLEANUP, TestSql.CONTENT_CLEANUP, TestSql.RECORD_CLEANUP, TestSql.STORAGE_CLEANUP],
    executionPhase = ExecutionPhase.BEFORE_TEST_METHOD,
)
@Sql(scripts = [TestSql.IDENTITY_CLEANUP, TestSql.CONTENT_CLEANUP, TestSql.RECORD_CLEANUP, TestSql.STORAGE_CLEANUP], executionPhase = ExecutionPhase.AFTER_TEST_METHOD)
class CommentsStressTest : P0ApiLoadTestSupport() {
    private val concurrency = intProperty("p0.comments.concurrency", 30)
    private val requests = intProperty("p0.comments.requests", 100)

    @BeforeEach
    fun setup() {
        configureP0Mocks()
    }

    @Test
    fun commentsAndRepliesRemainConsistentUnderConcurrency() {
        val tutorial = seedTutorial(seedUser("p0_comments_author"))
        val users = (0 until concurrency).map { seedUser("p0_comments_user_$it") }
        val tokens = users.map { bearer(it) }

        val topResults = runConcurrent(requests, concurrency) { index ->
            perform(
                jsonRequest(
                    post("/api/tutorials/${tutorial.tutorialId}/comments").header("Authorization", tokens[index % tokens.size]),
                    """{"content":"top comment $index"}""",
                )
            )
        }
        assertNoServerErrors(topResults)
        assertThat(topResults.map { it.status }.toSet()).containsOnly(200)
        val rootId = objectMapper.readTree(topResults.first().body)["data"]["id"].asLong()

        val replyResults = runConcurrent(requests, concurrency) { index ->
            perform(
                jsonRequest(
                    post("/api/tutorials/${tutorial.tutorialId}/comments").header("Authorization", tokens[index % tokens.size]),
                    """{"content":"reply $index","parentId":$rootId}""",
                )
            )
        }
        assertNoServerErrors(replyResults)
        assertThat(replyResults.map { it.status }.toSet()).containsOnly(200)
        val replyId = objectMapper.readTree(replyResults.first().body)["data"]["id"].asLong()

        val nestedReplyResults = runConcurrent(requests / 2, concurrency) { index ->
            perform(
                jsonRequest(
                    post("/api/tutorials/${tutorial.tutorialId}/comments").header("Authorization", tokens[index % tokens.size]),
                    """{"content":"nested reply $index","parentId":$replyId}""",
                )
            )
        }
        assertNoServerErrors(nestedReplyResults)
        assertThat(nestedReplyResults.map { it.status }.toSet()).containsOnly(200)

        val mixed = runConcurrent(requests, concurrency) { index ->
            if (index % 3 == 0) {
                perform(get("/api/tutorials/${tutorial.tutorialId}/comments").param("page", "1").param("size", "20"))
            } else {
                perform(
                    jsonRequest(
                        post("/api/tutorials/${tutorial.tutorialId}/comments").header("Authorization", tokens[index % tokens.size]),
                        """{"content":"mixed $index","parentId":$rootId}""",
                    )
                )
            }
        }
        assertNoServerErrors(mixed)
        assertThat(mixed.map { it.status }.toSet()).containsOnly(200)

        val invalidParent = perform(
            jsonRequest(
                post("/api/tutorials/${tutorial.tutorialId}/comments").header("Authorization", tokens.first()),
                """{"content":"bad","parentId":999999999}""",
            )
        )
        assertThat(invalidParent.response.status).isEqualTo(400)
        assertThat(objectMapper.readTree(invalidParent.response.contentAsString)["code"].asInt()).isEqualTo(ApiErrorCodes.COMMENT_PARENT_INVALID)

        val invalidContent = perform(
            jsonRequest(
                post("/api/tutorials/${tutorial.tutorialId}/comments").header("Authorization", tokens.first()),
                """{"content":" "}""",
            )
        )
        assertThat(invalidContent.response.status).isEqualTo(400)
        assertThat(objectMapper.readTree(invalidContent.response.contentAsString)["code"].asInt()).isEqualTo(ApiErrorCodes.COMMENT_CONTENT_INVALID)

        contentJdbc.update("INSERT INTO comments (tutorial_id, author_user_id, content, status) VALUES (?, ?, 'hidden comment', 'HIDDEN')", tutorial.tutorialId, users.first().id)
        val list = perform(get("/api/tutorials/${tutorial.tutorialId}/comments").param("page", "1").param("size", "20"))
        assertThat(list.response.status).isEqualTo(200)
        val root = objectMapper.readTree(list.response.contentAsString)
        val items = root["data"]["items"]
        assertThat(items.size()).isGreaterThan(0)
        assertThat(items[0].has("replies")).isTrue
        assertThat(items[0]["replies"].isArray).isTrue
        assertThat(list.response.contentAsString).doesNotContain("hidden comment")

        val badRootCount = contentJdbc.queryForObject(
            "SELECT COUNT(1) FROM comments WHERE tutorial_id = ? AND parent_id IS NOT NULL AND root_id <> ? AND (parent_id = ? OR root_id = ?)",
            Long::class.java,
            tutorial.tutorialId,
            rootId,
            rootId,
            rootId,
        ) ?: 0L
        assertThat(badRootCount).isEqualTo(0)

        val replyCount = contentJdbc.queryForObject(
            "SELECT COUNT(1) FROM comments WHERE tutorial_id = ? AND root_id = ? AND status = 'NORMAL'",
            Long::class.java,
            tutorial.tutorialId,
            rootId,
        ) ?: 0L
        assertThat(items[0]["replyCount"].asLong()).isLessThanOrEqualTo(replyCount)
    }

    private fun intProperty(name: String, defaultValue: Int): Int =
        System.getProperty(name)?.toIntOrNull() ?: defaultValue
}
