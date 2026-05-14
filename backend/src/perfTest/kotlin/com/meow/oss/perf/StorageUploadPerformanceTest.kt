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
class StorageUploadPerformanceTest : StorageIntegrationTestSupport() {

    @BeforeEach
    fun beforeEach() {
        cleanStorageDirectories()
    }

    @AfterEach
    fun afterEach() {
        cleanStorageDirectories()
    }

    @Test
    fun shouldReportUploadThroughputAndLatency() {
        val accessToken = createAccessToken("perf_upload")
        val keyPrefix = "perf/upload"
        val iterations = 20
        val payload = ByteArray(256 * 1024) { i -> (i % 251).toByte() }

        val latenciesMs = mutableListOf<Long>()
        val startAll = System.nanoTime()

        repeat(iterations) { i ->
            val key = "$keyPrefix/$i.bin"
            val writeToken = createWriteToken(accessToken, "public", key)
            val file = MockMultipartFile("file", "payload.bin", MediaType.APPLICATION_OCTET_STREAM_VALUE, payload)
            val start = System.nanoTime()
            mockMvc.perform(
                multipart("/file/public/$key")
                    .file(file)
                    .with { request -> request.method = "PUT"; request }
                    .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                    .header("X-Write-Token", writeToken),
            ).andExpect(status().isOk)
            latenciesMs += (System.nanoTime() - start) / 1_000_000
        }

        val totalNs = max(1L, System.nanoTime() - startAll)
        val totalMb = iterations * payload.size / 1024.0 / 1024.0
        val throughput = totalMb / (totalNs / 1_000_000_000.0)

        val p50 = percentile(latenciesMs, 0.50)
        val p95 = percentile(latenciesMs, 0.95)
        val p99 = percentile(latenciesMs, 0.99)

        println("[perf][upload] iterations=$iterations throughput_mb_s=$throughput p50_ms=$p50 p95_ms=$p95 p99_ms=$p99")

        org.assertj.core.api.Assertions.assertThat(throughput).isGreaterThan(0.0)
        org.assertj.core.api.Assertions.assertThat(p95).isGreaterThanOrEqualTo(p50)
    }

    private fun percentile(values: List<Long>, ratio: Double): Long {
        val sorted = values.sorted()
        val index = (ratio * (sorted.size - 1)).toInt().coerceIn(0, sorted.size - 1)
        return sorted[index]
    }
}
