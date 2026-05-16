package com.meow.oss.perf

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
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.request
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@Tag("perf")
class StorageMixedWorkloadPerformanceTest : StorageIntegrationTestSupport() {

    @BeforeEach
    fun beforeEach() {
        cleanStorageDirectories()
    }

    @AfterEach
    fun afterEach() {
        cleanStorageDirectories()
    }

    @Test
    fun shouldReportMixedReadWriteDeleteWorkload() {
        val accessToken = createAccessToken("perf_mixed")
        val executor = Executors.newFixedThreadPool(8)

        val results = executor.invokeAll((1..50).map { i ->
            Callable {
                val key = "perf/mixed/$i.txt"
                val token = createWriteToken(accessToken, "public", key)
                val deleteToken = createWriteToken(accessToken, "public", key, "oss:DeleteObject")
                val payload = "mixed-payload-$i"
                val file = MockMultipartFile("file", "m.txt", MediaType.TEXT_PLAIN_VALUE, payload.toByteArray())

                val start = System.nanoTime()
                mockMvc.perform(
                    multipart("/file/public/$key")
                        .file(file)
                        .with { request -> request.method = "PUT"; request }
                        .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                        .header("X-Write-Token", token),
                ).andExpect(status().isOk)

                val async = mockMvc.perform(get("/file/public/$key"))
                    .andExpect(request().asyncStarted())
                    .andReturn()
                mockMvc.perform(asyncDispatch(async)).andExpect(status().isOk)

                mockMvc.perform(
                    delete("/file/public/$key")
                        .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                        .header("X-Write-Token", deleteToken),
                ).andExpect(status().isOk)

                (System.nanoTime() - start) / 1_000_000
            }
        }).map { it.get() }

        executor.shutdown()
        executor.awaitTermination(2, TimeUnit.MINUTES)

        val avg = results.average()
        val max = results.maxOrNull() ?: 0L

        println("[perf][mixed] operations=${results.size} avg_ms=$avg max_ms=$max")

        org.assertj.core.api.Assertions.assertThat(avg).isGreaterThan(0.0)
    }
}
