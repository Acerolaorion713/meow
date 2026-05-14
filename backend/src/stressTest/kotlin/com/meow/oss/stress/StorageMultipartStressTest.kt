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
import org.springframework.test.context.TestPropertySource
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@Tag("stress")
@TestPropertySource(
    properties = [
        "meow.storage.local.multipart-part-size=65536",
        "meow.storage.local.multipart-min-part-size=1",
    ],
)
class StorageMultipartStressTest : StorageIntegrationTestSupport() {

    @BeforeEach
    fun beforeEach() {
        cleanStorageDirectories()
    }

    @AfterEach
    fun afterEach() {
        cleanStorageDirectories()
    }

    @Test
    fun shouldHandleHighPartCountMultipartUpload() {
        val accessToken = createAccessToken("stress_multipart_parts")
        val key = "stress/multipart/high-parts.bin"
        val writeToken = createWriteToken(accessToken, "public", key)

        val payloads = (0 until 40).map { idx ->
            ByteArray(64 * 1024) { i -> ((i + idx) % 251).toByte() }
        }
        val totalSize = payloads.sumOf { it.size }.toLong()
        val fileHash = sha256(payloads)

        val initiateResult = mockMvc.perform(
            post("/file/public/$key")
                .param("uploads", "1")
                .param("totalSize", totalSize.toString())
                .param("fileHash", fileHash)
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isOk)
            .andReturn()
        val uploadId = jsonTestUtil.readTree(initiateResult.response.contentAsString).path("data").path("uploadId").asText()

        payloads.forEachIndexed { idx, payload ->
            val part = MockMultipartFile("file", "part-${idx + 1}", MediaType.APPLICATION_OCTET_STREAM_VALUE, payload)
            mockMvc.perform(
                multipart("/file/public/$key")
                    .file(part)
                    .with { request -> request.method = "PUT"; request }
                    .param("uploadId", uploadId)
                    .param("partNumber", (idx + 1).toString())
                    .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                    .header("X-Write-Token", writeToken),
            ).andExpect(status().isOk)
        }

        mockMvc.perform(
            post("/file/public/$key")
                .param("uploadId", uploadId)
                .param("complete", "1")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isOk)
    }

    @Test
    fun shouldHandleConcurrentCompleteAttemptsWithoutServerError() {
        val accessToken = createAccessToken("stress_multipart_complete")
        val key = "stress/multipart/complete-race.bin"
        val writeToken = createWriteToken(accessToken, "public", key)
        val payloadBytes = "multipart-race".toByteArray()
        val totalSize = payloadBytes.size.toLong()
        val fileHash = sha256(payloadBytes)

        val initiateResult = mockMvc.perform(
            post("/file/public/$key")
                .param("uploads", "1")
                .param("totalSize", totalSize.toString())
                .param("fileHash", fileHash)
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isOk)
            .andReturn()
        val uploadId = jsonTestUtil.readTree(initiateResult.response.contentAsString).path("data").path("uploadId").asText()

        val payload = MockMultipartFile("file", "part-1", MediaType.APPLICATION_OCTET_STREAM_VALUE, payloadBytes)
        mockMvc.perform(
            multipart("/file/public/$key")
                .file(payload)
                .with { request -> request.method = "PUT"; request }
                .param("uploadId", uploadId)
                .param("partNumber", "1")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isOk)

        val executor = Executors.newFixedThreadPool(4)
        val statuses = executor.invokeAll((1..4).map {
            Callable {
                mockMvc.perform(
                    post("/file/public/$key")
                        .param("uploadId", uploadId)
                        .param("complete", "1")
                        .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                        .header("X-Write-Token", writeToken),
                ).andReturn().response.status
            }
        }).map { it.get() }

        executor.shutdown()
        executor.awaitTermination(1, TimeUnit.MINUTES)

        org.assertj.core.api.Assertions.assertThat(statuses.none { it >= 500 }).isTrue()
    }

    private fun sha256(bytes: ByteArray): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        return digest.digest(bytes).joinToString("") { "%02x".format(it) }
    }

    private fun sha256(payloads: List<ByteArray>): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        payloads.forEach { digest.update(it) }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
