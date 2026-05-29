package com.meow.tutorial.perf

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

@Tag("perf")
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Sql(
    scripts = [TestSql.IDENTITY_SCHEMA, TestSql.CONTENT_SCHEMA, TestSql.RECORD_SCHEMA, TestSql.STORAGE_SCHEMA, TestSql.IDENTITY_CLEANUP, TestSql.CONTENT_CLEANUP, TestSql.RECORD_CLEANUP, TestSql.STORAGE_CLEANUP],
    executionPhase = ExecutionPhase.BEFORE_TEST_METHOD,
)
@Sql(scripts = [TestSql.IDENTITY_CLEANUP, TestSql.CONTENT_CLEANUP, TestSql.RECORD_CLEANUP, TestSql.STORAGE_CLEANUP], executionPhase = ExecutionPhase.AFTER_TEST_METHOD)
class HomeFeedPerformanceTest : P0ApiLoadTestSupport() {
    private lateinit var viewerToken: String
    private var seeded = false

    @BeforeEach
    fun setup() {
        configureP0Mocks()
        val viewer = seedUser("p0_home_viewer")
        viewerToken = bearer(viewer)
        val author = seedUser("p0_home_author")
        val size = intProperty("p0.home.feed.size", 500).coerceAtLeast(500)
        if (!seeded) {
            repeat(size) { index ->
                val seed = seedTutorial(author, "P0 Perf Tutorial $index", "p0 perf keyword-${index % 10} summary")
                if (index % 2 == 0) {
                    recordJdbc.update("INSERT INTO likes (user_id, tutorial_id) VALUES (?, ?)", viewer.id, seed.tutorialId)
                }
                if (index % 3 == 0) {
                    recordJdbc.update("INSERT INTO saves (user_id, tutorial_id) VALUES (?, ?)", viewer.id, seed.tutorialId)
                }
                if (index % 4 == 0) {
                    contentJdbc.update("INSERT INTO comments (tutorial_id, author_user_id, content, status) VALUES (?, ?, ?, 'NORMAL')", seed.tutorialId, viewer.id, "perf comment $index")
                }
            }
            seeded = true
        }
    }

    @Test
    fun homeFeedPerformance() {
        val iterations = intProperty("p0.home.feed.iterations", 100)
        val pageSize = intProperty("p0.home.feed.pageSize", 20)
        val scenarios = listOf<(Int) -> org.springframework.test.web.servlet.MvcResult>(
            { perform(get("/api/tutorials").param("page", "1").param("size", pageSize.toString())) },
            { perform(get("/api/tutorials").header("Authorization", viewerToken).param("page", "1").param("size", pageSize.toString())) },
            { perform(get("/api/tutorials").param("keyword", "keyword-${it % 10}").param("page", "1").param("size", pageSize.toString())) },
            { perform(get("/api/tutorials").param("sort", "LATEST").param("page", ((it % 5) + 1).toString()).param("size", pageSize.toString())) },
            { perform(get("/api/tutorials").param("sort", "HOT").param("page", "1").param("size", pageSize.toString())) },
            { perform(get("/api/tutorials").param("sort", "RECOMMENDED").param("page", "1").param("size", pageSize.toString())) },
        )
        val summary = measure("home-feed", iterations) { index ->
            scenarios[index % scenarios.size](index)
        }
        assertThat(summary.errors).isZero()

        val sanity = perform(get("/api/tutorials").header("Authorization", viewerToken).param("page", "1").param("size", pageSize.toString()))
        assertThat(sanity.response.status).isBetween(200, 299)
        val root = objectMapper.readTree(sanity.response.contentAsString)
        assertThat(root["data"]["items"].size()).isEqualTo(pageSize)
        assertThat(root["data"]["items"][0]["stats"]["likeCount"].asLong()).isGreaterThanOrEqualTo(0)
        assertThat(root["data"]["items"][0]["viewerState"]).isNotNull
    }

    private fun intProperty(name: String, defaultValue: Int): Int =
        System.getProperty(name)?.toIntOrNull() ?: defaultValue
}
