package com.meow.oss.stress

import com.meow.oss.integration.StorageIntegrationTestSupport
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
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@Tag("stress")
class StorageConcurrentWriteStressTest : StorageIntegrationTestSupport() {

    @BeforeEach
    fun beforeEach() {
        cleanStorageDirectories()
    }

    @AfterEach
    fun afterEach() {
        cleanStorageDirectories()
    }

    @Test
    fun shouldHandleConcurrentWritesToSameKey() {
        val accessToken = createAccessToken("stress_write_same_key")
        val key = "stress/concurrent/same-key.txt"
        val writeToken = createWriteToken(accessToken, "public", key)

        val executor = Executors.newFixedThreadPool(8)
        val tasks = (1..20).map { i ->
            Callable {
                val file = MockMultipartFile("file", "same-$i.txt", MediaType.TEXT_PLAIN_VALUE, "payload-$i".toByteArray())
                runCatching {
                    mockMvc.perform(
                        multipart("/file/public/$key")
                            .file(file)
                            .with { request -> request.method = "PUT"; request }
                            .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                            .header("X-Write-Token", writeToken),
                    ).andExpect(status().isOk)
                }.isSuccess
            }
        }

        val results = executor.invokeAll(tasks).map { it.get() }
        executor.shutdown()
        executor.awaitTermination(1, TimeUnit.MINUTES)

        org.assertj.core.api.Assertions.assertThat(results.count { it }).isGreaterThan(0)

        val meta = objectMetaDataMapper.findByBucketAndKey("public", key)
        org.assertj.core.api.Assertions.assertThat(meta).isNotNull
        org.assertj.core.api.Assertions.assertThat(java.nio.file.Files.exists(java.nio.file.Path.of(meta!!.physicalPath))).isTrue()
    }

    @Test
    fun shouldDeduplicateWhenSameContentUploadedConcurrently() {
        val accessToken = createAccessToken("stress_write_dedupe")
        val executor = Executors.newFixedThreadPool(8)
        val sharedContent = "same-content-across-keys".toByteArray()

        val keys = (1..16).map { "stress/concurrent/key-$it.txt" }
        val tasks = keys.map { key ->
            Callable {
                val token = createWriteToken(accessToken, "public", key)
                val file = MockMultipartFile("file", "k.txt", MediaType.TEXT_PLAIN_VALUE, sharedContent)
                mockMvc.perform(
                    multipart("/file/public/$key")
                        .file(file)
                        .with { request -> request.method = "PUT"; request }
                        .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                        .header("X-Write-Token", token),
                ).andExpect(status().isOk)
            }
        }

        executor.invokeAll(tasks)
        executor.shutdown()
        executor.awaitTermination(2, TimeUnit.MINUTES)

        val physicalPaths = keys.mapNotNull { objectMetaDataMapper.findByBucketAndKey("public", it)?.physicalPath }.toSet()
        org.assertj.core.api.Assertions.assertThat(physicalPaths).hasSize(1)
    }
}
