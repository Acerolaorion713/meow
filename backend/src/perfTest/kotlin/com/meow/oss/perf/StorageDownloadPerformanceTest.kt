package com.meow.oss.perf

import com.meow.oss.integration.StorageIntegrationTestSupport
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.max
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.mock.web.MockMultipartFile
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.request
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@Tag("perf")
class StorageDownloadPerformanceTest : StorageIntegrationTestSupport() {

    @BeforeEach
    fun beforeEach() {
        cleanStorageDirectories()
    }

    @AfterEach
    fun afterEach() {
        cleanStorageDirectories()
    }

    @Test
    fun shouldReportHotFileRangeDownloadLatency() {
        val accessToken = createAccessToken("perf_download")
        val key = "perf/download/hot.bin"
        val writeToken = createWriteToken(accessToken, "public", key)
        val payload = ByteArray(1024 * 1024) { i -> (i % 251).toByte() }

        mockMvc.perform(
            multipart("/file/public/$key")
                .file(MockMultipartFile("file", "hot.bin", MediaType.APPLICATION_OCTET_STREAM_VALUE, payload))
                .with { request -> request.method = "PUT"; request }
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isOk)

        val executor = Executors.newFixedThreadPool(8)
        val latencies = executor.invokeAll((1..64).map {
            Callable {
                val start = System.nanoTime()
                val async = mockMvc.perform(get("/file/public/$key").header(HttpHeaders.RANGE, "bytes=0-65535"))
                    .andExpect(request().asyncStarted())
                    .andReturn()
                mockMvc.perform(asyncDispatch(async)).andExpect(status().isPartialContent)
                (System.nanoTime() - start) / 1_000_000
            }
        }).map { it.get() }

        executor.shutdown()
        executor.awaitTermination(1, TimeUnit.MINUTES)

        val p50 = percentile(latencies, 0.50)
        val p95 = percentile(latencies, 0.95)
        val p99 = percentile(latencies, 0.99)
        val avg = latencies.average()

        println("[perf][download] avg_ms=$avg p50_ms=$p50 p95_ms=$p95 p99_ms=$p99")

        org.assertj.core.api.Assertions.assertThat(avg).isGreaterThan(0.0)
        org.assertj.core.api.Assertions.assertThat(p99).isGreaterThanOrEqualTo(p95)
    }

    private fun percentile(values: List<Long>, ratio: Double): Long {
        val sorted = values.sorted()
        val index = (ratio * max(0, sorted.size - 1)).toInt().coerceIn(0, sorted.size - 1)
        return sorted[index]
    }
}
