package com.meow.resource.stress

import com.meow.common.util.TestSql
import com.meow.p0.P0ApiLoadTestSupport
import com.meow.p0.P0_SHA
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.anyString
import org.mockito.Mockito.`when`
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.jdbc.Sql
import org.springframework.test.context.jdbc.Sql.ExecutionPhase
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete

@Tag("stress")
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Sql(
    scripts = [TestSql.IDENTITY_SCHEMA, TestSql.CONTENT_SCHEMA, TestSql.RECORD_SCHEMA, TestSql.STORAGE_SCHEMA, TestSql.IDENTITY_CLEANUP, TestSql.CONTENT_CLEANUP, TestSql.RECORD_CLEANUP, TestSql.STORAGE_CLEANUP],
    executionPhase = ExecutionPhase.BEFORE_TEST_METHOD,
)
@Sql(scripts = [TestSql.IDENTITY_CLEANUP, TestSql.CONTENT_CLEANUP, TestSql.RECORD_CLEANUP, TestSql.STORAGE_CLEANUP], executionPhase = ExecutionPhase.AFTER_TEST_METHOD)
class ResourceStableUrlStressTest : P0ApiLoadTestSupport() {
    private val concurrency = intProperty("p0.resource.concurrency", 50)
    private val requests = intProperty("p0.resource.requests", 200)

    @BeforeEach
    fun setup() {
        configureP0Mocks()
        `when`(storageHeadClient.head(anyString())).thenAnswer { invocation ->
            val url = invocation.arguments[0] as String
            com.meow.resource.dto.StorageObjectHead(
                sizeBytes = 10,
                sha256 = P0_SHA,
                contentType = when {
                    url.endsWith(".png") -> "image/png"
                    url.endsWith(".md") -> "text/markdown"
                    else -> "application/octet-stream"
                },
            )
        }
    }

    @Test
    fun stableResourceUrlsAreConcurrentSafe() {
        val author = seedUser("p0_resource_author")
        val token = bearer(author)
        val tutorial = seedTutorial(author)
        val cases = listOf(
            UploadCase("tutorial-source", "TUTORIAL_SOURCE", "TUTORIAL", tutorial.tutorialId, "upload_tutorial_source", "tutorial.md", "text/markdown"),
            UploadCase("cover", "IMAGE", "TUTORIAL", tutorial.tutorialId, "upload_cover", "cover.png", "image/png"),
            UploadCase("avatar", "AVATAR", "USER", author.id!!, "upload_avatar", "avatar.png", "image/png"),
        )

        cases.forEach { uploadCase ->
            val results = runConcurrent(requests, concurrency) {
                perform(jsonRequest(post("/api/resources/upload-sessions").header("Authorization", token), uploadCase.requestBody()))
            }
            assertNoServerErrors(results)
            assertThat(results.map { it.status }.toSet()).containsOnly(200)
            val resourceIds = results.map { objectMapper.readTree(it.body)["data"]["resourceId"].asLong() }.toSet()
            val sessionIds = results.map { objectMapper.readTree(it.body)["data"]["uploadSessionId"].asText() }.toSet()
            assertThat(resourceIds).hasSize(1)
            assertThat(sessionIds).hasSize(requests)
            assertThat(contentJdbc.queryForObject("SELECT COUNT(1) FROM resources WHERE id = ?", Long::class.java, resourceIds.first())).isEqualTo(1)

            val complete = perform(post("/api/resources/upload-sessions/${sessionIds.first()}/complete").header("Authorization", token))
            assertThat(complete.response.status).isEqualTo(200)
            val ready = perform(get("/api/resources/${resourceIds.first()}").header("Authorization", token))
            assertThat(ready.response.status).isEqualTo(200)
            val readyData = objectMapper.readTree(ready.response.contentAsString)["data"]
            assertThat(readyData["status"].asText()).isEqualTo("READY")
            assertThat(readyData["contentType"].asText()).isEqualTo(uploadCase.contentType)

            val afterReady = perform(jsonRequest(post("/api/resources/upload-sessions").header("Authorization", token), uploadCase.requestBody("application/octet-stream")))
            assertThat(afterReady.response.status).isEqualTo(200)
            val stillReady = perform(get("/api/resources/${resourceIds.first()}").header("Authorization", token))
            val stillReadyData = objectMapper.readTree(stillReady.response.contentAsString)["data"]
            assertThat(stillReadyData["status"].asText()).isEqualTo("READY")
            assertThat(stillReadyData["contentType"].asText()).isEqualTo(uploadCase.contentType)

            val deleted = perform(delete("/api/resources/${resourceIds.first()}").header("Authorization", token))
            assertThat(deleted.response.status).isEqualTo(200)
            assertThat(
                contentJdbc.queryForObject(
                    "SELECT status FROM resources WHERE id = ?",
                    String::class.java,
                    resourceIds.first(),
                ),
            ).isEqualTo("DELETED")

            val recreated = perform(jsonRequest(post("/api/resources/upload-sessions").header("Authorization", token), uploadCase.requestBody()))
            assertThat(recreated.response.status).isEqualTo(200)
            val recreatedData = objectMapper.readTree(recreated.response.contentAsString)["data"]
            assertThat(recreatedData["resourceId"].asLong()).isEqualTo(resourceIds.first())
            assertThat(
                contentJdbc.queryForObject(
                    "SELECT status FROM resources WHERE url = ? AND deleted_at IS NULL",
                    String::class.java,
                    recreatedData["url"].asText(),
                ),
            ).isEqualTo("CREATED")
        }
    }

    private data class UploadCase(
        val label: String,
        val resourceType: String,
        val ownerType: String,
        val ownerId: Long,
        val purpose: String,
        val fileName: String,
        val contentType: String,
    ) {
        fun requestBody(overrideContentType: String = contentType): String =
            """{"resourceType":"$resourceType","ownerType":"$ownerType","ownerId":$ownerId,"purpose":"$purpose","fileName":"$fileName","contentType":"$overrideContentType","sha256":"$P0_SHA"}"""
    }

    private fun intProperty(name: String, defaultValue: Int): Int =
        System.getProperty(name)?.toIntOrNull() ?: defaultValue
}
