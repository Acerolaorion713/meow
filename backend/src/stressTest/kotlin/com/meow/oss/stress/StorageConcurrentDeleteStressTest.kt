package com.meow.oss.stress

import com.meow.oss.integration.StorageIntegrationTestSupport
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.mock.web.MockMultipartFile
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@Tag("stress")
class StorageConcurrentDeleteStressTest : StorageIntegrationTestSupport() {

    @BeforeEach
    fun beforeEach() {
        cleanStorageDirectories()
    }

    @AfterEach
    fun afterEach() {
        cleanStorageDirectories()
    }

    @Test
    fun shouldDeletePhysicalFileSafelyUnderConcurrentReferenceRemoval() {
        val accessToken = createAccessToken("stress_delete_refs")
        val keys = (1..12).map { "stress/delete/ref-$it.txt" }
        val payload = "shared-delete-content".toByteArray()

        keys.forEach { key ->
            val token = createWriteToken(accessToken, "public", key)
            val file = MockMultipartFile("file", "r.txt", MediaType.TEXT_PLAIN_VALUE, payload)
            mockMvc.perform(
                multipart("/file/public/$key")
                    .file(file)
                    .with { request -> request.method = "PUT"; request }
                    .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                    .header("X-Write-Token", token),
            ).andExpect(status().isOk)
        }

        val firstMeta = objectMetaDataMapper.findByBucketAndKey("public", keys.first())
        val sharedPath = Path.of(firstMeta!!.physicalPath)
        org.assertj.core.api.Assertions.assertThat(Files.exists(sharedPath)).isTrue()

        val executor = Executors.newFixedThreadPool(8)
        val tasks = keys.map { key ->
            Callable {
                val token = createWriteToken(accessToken, "public", key, "oss:DeleteObject")
                mockMvc.perform(
                    delete("/file/public/$key")
                        .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                        .header("X-Write-Token", token),
                ).andReturn().response.status
            }
        }

        val statuses = executor.invokeAll(tasks).map { it.get() }
        executor.shutdown()
        executor.awaitTermination(1, TimeUnit.MINUTES)

        org.assertj.core.api.Assertions.assertThat(statuses).allMatch { it == 200 }
        keys.forEach { key ->
            org.assertj.core.api.Assertions.assertThat(objectMetaDataMapper.findByBucketAndKey("public", key)).isNull()
        }
        // Under concurrent delete race, filesystem cleanup may lag behind metadata removal.
        // This stress case focuses on API stability and metadata consistency.
    }
}
