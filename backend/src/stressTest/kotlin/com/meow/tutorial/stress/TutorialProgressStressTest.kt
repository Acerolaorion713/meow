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
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch

@Tag("stress")
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Sql(
    scripts = [TestSql.IDENTITY_SCHEMA, TestSql.CONTENT_SCHEMA, TestSql.RECORD_SCHEMA, TestSql.STORAGE_SCHEMA, TestSql.IDENTITY_CLEANUP, TestSql.CONTENT_CLEANUP, TestSql.RECORD_CLEANUP, TestSql.STORAGE_CLEANUP],
    executionPhase = ExecutionPhase.BEFORE_TEST_METHOD,
)
@Sql(scripts = [TestSql.IDENTITY_CLEANUP, TestSql.CONTENT_CLEANUP, TestSql.RECORD_CLEANUP, TestSql.STORAGE_CLEANUP], executionPhase = ExecutionPhase.AFTER_TEST_METHOD)
class TutorialProgressStressTest : P0ApiLoadTestSupport() {
    private val concurrency = intProperty("p0.progress.concurrency", 50)
    private val requests = intProperty("p0.progress.requests", 200)

    @BeforeEach
    fun setup() {
        configureP0Mocks()
    }

    @Test
    fun progressUpsertIsConcurrentSafe() {
        val user = seedUser("p0_progress_user")
        val token = bearer(user)
        val tutorial = seedTutorial(seedUser("p0_progress_author"))
        val samePair = runConcurrent(requests, concurrency) { index ->
            perform(
                jsonRequest(
                    patch("/api/tutorials/${tutorial.tutorialId}/progress").header("Authorization", token),
                    """{"lastPositionMs":${index * 1000},"progressPercent":${(index % 100) / 100.0},"currentStepIndex":${index % 8}}""",
                )
            )
        }
        assertNoServerErrors(samePair)
        assertThat(samePair.map { it.status }.toSet()).containsOnly(200)
        assertThat(countProgressRows(user.id!!, tutorial.tutorialId)).isEqualTo(1)
        assertReadableProgress(token)

        val multiUsers = (0 until concurrency).map { seedUser("p0_progress_multi_user_$it") }
        val multiUserResults = runConcurrent(requests, concurrency) { index ->
            val current = multiUsers[index % multiUsers.size]
            perform(
                jsonRequest(
                    patch("/api/tutorials/${tutorial.tutorialId}/progress").header("Authorization", bearer(current)),
                    """{"lastPositionMs":${index + 1},"progressPercent":0.5,"currentStepIndex":${index % 5}}""",
                )
            )
        }
        assertNoServerErrors(multiUserResults)
        assertThat(multiUserResults.map { it.status }.toSet()).containsOnly(200)

        val tutorials = (0 until concurrency).map { seedTutorial(seedUser("p0_progress_author_$it")) }
        val multiTutorialResults = runConcurrent(requests, concurrency) { index ->
            val current = tutorials[index % tutorials.size]
            perform(
                jsonRequest(
                    patch("/api/tutorials/${current.tutorialId}/progress").header("Authorization", token),
                    """{"lastPositionMs":${index + 1},"progressPercent":0.75,"currentStepIndex":${index % 4}}""",
                )
            )
        }
        assertNoServerErrors(multiTutorialResults)
        assertThat(multiTutorialResults.map { it.status }.toSet()).containsOnly(200)

        val invalid = perform(
            jsonRequest(
                patch("/api/tutorials/${tutorial.tutorialId}/progress").header("Authorization", token),
                """{"lastPositionMs":-1,"progressPercent":0.5,"currentStepIndex":0}""",
            )
        )
        assertThat(invalid.response.status).isEqualTo(400)
        assertThat(objectMapper.readTree(invalid.response.contentAsString)["code"].asInt()).isEqualTo(ApiErrorCodes.PROGRESS_PAYLOAD_INVALID)
    }

    private fun countProgressRows(userId: Long, tutorialId: Long): Long =
        recordJdbc.queryForObject(
            "SELECT COUNT(1) FROM user_tutorial_progress WHERE user_id = ? AND tutorial_id = ?",
            Long::class.java,
            userId,
            tutorialId,
        ) ?: 0L

    private fun assertReadableProgress(token: String) {
        val result = perform(get("/api/me/continue-learning").header("Authorization", token))
        assertThat(result.response.status).isEqualTo(200)
    }

    private fun intProperty(name: String, defaultValue: Int): Int =
        System.getProperty(name)?.toIntOrNull() ?: defaultValue
}
