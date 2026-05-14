package com.meow.oss.perf

import com.meow.oss.integration.StorageIntegrationTestSupport
import kotlin.math.max
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.mock.web.MockMultipartFile
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@Tag("perf")
class StorageDedupePerformanceTest : StorageIntegrationTestSupport() {

    @BeforeEach
    fun beforeEach() {
        cleanStorageDirectories()
    }

    @AfterEach
    fun afterEach() {
        cleanStorageDirectories()
    }

    @Test
    fun shouldReportDedupeHitPerformance() {
        val accessToken = createAccessToken("perf_dedupe")
        val payload = "dedupe-perf-content".repeat(1024).toByteArray()
        val iterations = 30

        val latencies = mutableListOf<Long>()
        repeat(iterations) { i ->
            val key = "perf/dedupe/$i.txt"
            val token = createWriteToken(accessToken, "public", key)
            val file = MockMultipartFile("file", "dedupe.txt", MediaType.TEXT_PLAIN_VALUE, payload)
            val start = System.nanoTime()
            mockMvc.perform(
                multipart("/file/public/$key")
                    .file(file)
                    .with { request -> request.method = "PUT"; request }
                    .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                    .header("X-Write-Token", token),
            ).andExpect(status().isOk)
            latencies += (System.nanoTime() - start) / 1_000_000
        }

        val physicalPaths = (0 until iterations)
            .mapNotNull { objectMetaDataMapper.findByBucketAndKey("public", "perf/dedupe/$it.txt")?.physicalPath }
            .toSet()

        val avg = latencies.average()
        val p95 = percentile(latencies, 0.95)

        println("[perf][dedupe] avg_ms=$avg p95_ms=$p95 unique_physical_paths=${physicalPaths.size}")

        org.assertj.core.api.Assertions.assertThat(avg).isGreaterThan(0.0)
        org.assertj.core.api.Assertions.assertThat(physicalPaths).hasSize(1)
    }

    private fun percentile(values: List<Long>, ratio: Double): Long {
        val sorted = values.sorted()
        val index = (ratio * max(0, sorted.size - 1)).toInt().coerceIn(0, sorted.size - 1)
        return sorted[index]
    }
}
