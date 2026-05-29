package com.meow.tutorial.perf

import com.meow.common.util.TestSql
import com.meow.p0.P0ApiLoadTestSupport
import com.meow.p0.TutorialSeed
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
class WorkspacePerformanceTest : P0ApiLoadTestSupport() {
    private lateinit var tutorials: List<TutorialSeed>
    private lateinit var viewerToken: String
    private lateinit var authorToken: String

    @BeforeEach
    fun setup() {
        configureP0Mocks()
        val viewer = seedUser("p0_workspace_viewer")
        val author = seedUser("p0_workspace_author")
        viewerToken = bearer(viewer)
        authorToken = bearer(author)
        tutorials = (0 until intProperty("p0.workspace.tutorials", 20)).map { index ->
            seedTutorial(author, "P0 Workspace Tutorial $index", "workspace perf summary $index").also {
                seedEngagement(it, viewer, otherUsers = 3)
            }
        }
    }

    @Test
    fun workspacePerformance() {
        val iterations = intProperty("p0.workspace.iterations", 100)
        val scenarios = listOf<(Int) -> org.springframework.test.web.servlet.MvcResult>(
            { perform(get("/api/tutorials/${tutorials[it % tutorials.size].tutorialId}/workspace")) },
            { perform(get("/api/tutorials/${tutorials[it % tutorials.size].tutorialId}/workspace").header("Authorization", viewerToken)) },
            { perform(get("/api/tutorials/${tutorials[it % tutorials.size].tutorialId}/workspace").header("Authorization", authorToken)) },
        )
        val summary = measure("workspace", iterations) { index -> scenarios[index % scenarios.size](index) }
        assertThat(summary.errors).isZero()

        val sanity = perform(get("/api/tutorials/${tutorials.first().tutorialId}/workspace").header("Authorization", viewerToken))
        assertThat(sanity.response.status).isBetween(200, 299)
        val data = objectMapper.readTree(sanity.response.contentAsString)["data"]
        assertThat(data["tutorial"]["stats"]["likeCount"].asLong()).isGreaterThanOrEqualTo(1)
        assertThat(data["viewerState"]["liked"].asBoolean()).isTrue
        assertThat(data["viewerState"]["saved"].asBoolean()).isTrue
        assertThat(data["author"]["followed"].asBoolean()).isTrue
        assertThat(data["viewerState"]["progressPercent"].asDouble()).isGreaterThan(0.0)
    }

    private fun intProperty(name: String, defaultValue: Int): Int =
        System.getProperty(name)?.toIntOrNull() ?: defaultValue
}
