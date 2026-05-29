package com.meow.tutorial.stress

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
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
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
class InteractionStressTest : P0ApiLoadTestSupport() {
    private val concurrency = intProperty("p0.interaction.concurrency", 50)
    private val requests = intProperty("p0.interaction.requests", 200)

    @BeforeEach
    fun setup() {
        configureP0Mocks()
    }

    @Test
    fun likeSaveFollowTogglesAreConcurrentIdempotent() {
        val viewer = seedUser("p0_interaction_viewer")
        val token = bearer(viewer)
        val tutorial = seedTutorial(seedUser("p0_interaction_author"))

        assertToggle("like", expectedAfterEnable = 1, expectedAfterDisable = 0,
            enable = { perform(post("/api/tutorials/${tutorial.tutorialId}/like").header("Authorization", token)) },
            disable = { perform(delete("/api/tutorials/${tutorial.tutorialId}/like").header("Authorization", token)) },
            count = { countRows("SELECT COUNT(1) FROM likes WHERE user_id = ? AND tutorial_id = ?", viewer.id, tutorial.tutorialId) },
        )
        assertToggle("save", expectedAfterEnable = 1, expectedAfterDisable = 0,
            enable = { perform(post("/api/tutorials/${tutorial.tutorialId}/save").header("Authorization", token)) },
            disable = { perform(delete("/api/tutorials/${tutorial.tutorialId}/save").header("Authorization", token)) },
            count = { countRows("SELECT COUNT(1) FROM saves WHERE user_id = ? AND tutorial_id = ?", viewer.id, tutorial.tutorialId) },
        )
        assertToggle("follow", expectedAfterEnable = 1, expectedAfterDisable = 0,
            enable = { perform(post("/api/users/${tutorial.author.id}/follow").header("Authorization", token)) },
            disable = { perform(delete("/api/users/${tutorial.author.id}/follow").header("Authorization", token)) },
            count = { countRows("SELECT COUNT(1) FROM user_follows WHERE follower_user_id = ? AND target_user_id = ?", viewer.id, tutorial.author.id) },
        )

        val mixedLike = runConcurrent(requests, concurrency) { index ->
            if (index % 2 == 0) perform(post("/api/tutorials/${tutorial.tutorialId}/like").header("Authorization", token))
            else perform(delete("/api/tutorials/${tutorial.tutorialId}/like").header("Authorization", token))
        }
        assertNoServerErrors(mixedLike)
        assertThat(countRows("SELECT COUNT(1) FROM likes WHERE user_id = ? AND tutorial_id = ?", viewer.id, tutorial.tutorialId)).isBetween(0, 1)

        val mixedSave = runConcurrent(requests, concurrency) { index ->
            if (index % 2 == 0) perform(post("/api/tutorials/${tutorial.tutorialId}/save").header("Authorization", token))
            else perform(delete("/api/tutorials/${tutorial.tutorialId}/save").header("Authorization", token))
        }
        assertNoServerErrors(mixedSave)
        assertThat(countRows("SELECT COUNT(1) FROM saves WHERE user_id = ? AND tutorial_id = ?", viewer.id, tutorial.tutorialId)).isBetween(0, 1)

        val mixedFollow = runConcurrent(requests, concurrency) { index ->
            if (index % 2 == 0) perform(post("/api/users/${tutorial.author.id}/follow").header("Authorization", token))
            else perform(delete("/api/users/${tutorial.author.id}/follow").header("Authorization", token))
        }
        assertNoServerErrors(mixedFollow)
        assertThat(countRows("SELECT COUNT(1) FROM user_follows WHERE follower_user_id = ? AND target_user_id = ?", viewer.id, tutorial.author.id)).isBetween(0, 1)

        val home = perform(get("/api/tutorials").header("Authorization", token).param("keyword", tutorial.tutorialId.toString()))
        assertThat(home.response.status).isBetween(200, 299)
        val workspace = perform(get("/api/tutorials/${tutorial.tutorialId}/workspace").header("Authorization", token))
        assertThat(workspace.response.status).isBetween(200, 299)
    }

    private fun assertToggle(
        label: String,
        expectedAfterEnable: Long,
        expectedAfterDisable: Long,
        enable: () -> org.springframework.test.web.servlet.MvcResult,
        disable: () -> org.springframework.test.web.servlet.MvcResult,
        count: () -> Long,
    ) {
        val enabled = runConcurrent(requests, concurrency) { enable() }
        assertNoServerErrors(enabled)
        assertThat(enabled.map { it.status }.toSet()).containsOnly(200)
        assertThat(count()).describedAs("$label enabled count").isEqualTo(expectedAfterEnable)

        val disabled = runConcurrent(requests, concurrency) { disable() }
        assertNoServerErrors(disabled)
        assertThat(disabled.map { it.status }.toSet()).containsOnly(200)
        assertThat(count()).describedAs("$label disabled count").isEqualTo(expectedAfterDisable)
    }

    private fun intProperty(name: String, defaultValue: Int): Int =
        System.getProperty(name)?.toIntOrNull() ?: defaultValue
}
