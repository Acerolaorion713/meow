package com.meow.oss.stress

import com.meow.oss.integration.StorageIntegrationTestSupport
import java.security.MessageDigest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.mock.web.MockMultipartFile
import org.springframework.test.context.TestPropertySource
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.header
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.request
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@Tag("stress")
@TestPropertySource(
    properties = [
        "meow.storage.local.multipart-part-size=262144",
        "meow.storage.local.multipart-min-part-size=1",
    ],
)
class StorageLargeFileStressTest : StorageIntegrationTestSupport() {

    @BeforeEach
    fun beforeEach() {
        cleanStorageDirectories()
    }

    @AfterEach
    fun afterEach() {
        cleanStorageDirectories()
    }

    @Test
    fun shouldUploadAndDownloadLargePayload() {
        val accessToken = createAccessToken("stress_large_single")
        val key = "stress/large/single.bin"
        val writeToken = createWriteToken(accessToken, "public", key)

        val payload = ByteArray(8 * 1024 * 1024) { i -> (i % 251).toByte() }
        val upload = MockMultipartFile("file", "single.bin", MediaType.APPLICATION_OCTET_STREAM_VALUE, payload)

        mockMvc.perform(
            multipart("/file/public/$key")
                .file(upload)
                .with { request -> request.method = "PUT"; request }
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isOk)

        val result = mockMvc.perform(get("/file/public/$key"))
            .andExpect(request().asyncStarted())
            .andReturn()

        val response = mockMvc.perform(asyncDispatch(result))
            .andExpect(status().isOk)
            .andReturn()

        val actual = response.response.contentAsByteArray
        org.assertj.core.api.Assertions.assertThat(actual.size).isEqualTo(payload.size)
        org.assertj.core.api.Assertions.assertThat(sha256(actual)).isEqualTo(sha256(payload))
    }

    @Test
    fun shouldSupportLargeMultipartAndCleanupTemp() {
        val accessToken = createAccessToken("stress_large_multipart")
        val key = "stress/large/multipart.bin"
        val writeToken = createWriteToken(accessToken, "public", key)

        val parts = 24
        val partSize = 256 * 1024
        val payloads = (0 until parts).map { idx ->
            ByteArray(partSize) { i -> ((i + idx) % 251).toByte() }
        }
        val totalSize = payloads.sumOf { it.size }.toLong()
        val fullHash = sha256(payloads)

        val initiateResult = mockMvc.perform(
            post("/file/public/$key")
                .param("uploads", "1")
                .param("totalSize", totalSize.toString())
                .param("fileHash", fullHash)
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isOk)
            .andReturn()
        val uploadId = jsonTestUtil.readTree(initiateResult.response.contentAsString).path("data").path("uploadId").asText()

        payloads.forEachIndexed { idx, bytes ->
            val part = MockMultipartFile("file", "part-${idx + 1}", MediaType.APPLICATION_OCTET_STREAM_VALUE, bytes)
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

        val uploadDir = java.nio.file.Path.of(storageTempPath, uploadId)
        org.assertj.core.api.Assertions.assertThat(java.nio.file.Files.exists(uploadDir)).isFalse()

        mockMvc.perform(get("/file/public/$key").param("meta", "1"))
            .andExpect(status().isOk)
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.data.size").value(parts * partSize))
    }

    @Test
    fun shouldServeTailRangeForLargeObject() {
        val accessToken = createAccessToken("stress_large_range")
        val key = "stress/large/range.bin"
        val writeToken = createWriteToken(accessToken, "public", key)

        val payload = ByteArray(4 * 1024 * 1024) { i -> (i % 127).toByte() }
        val upload = MockMultipartFile("file", "range.bin", MediaType.APPLICATION_OCTET_STREAM_VALUE, payload)

        mockMvc.perform(
            multipart("/file/public/$key")
                .file(upload)
                .with { request -> request.method = "PUT"; request }
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isOk)

        val start = payload.size - 1024
        val rangeResult = mockMvc.perform(
            get("/file/public/$key").header(HttpHeaders.RANGE, "bytes=$start-${payload.size - 1}"),
        ).andExpect(request().asyncStarted())
            .andReturn()

        mockMvc.perform(asyncDispatch(rangeResult))
            .andExpect(status().isPartialContent)
            .andExpect(header().string(HttpHeaders.CONTENT_RANGE, "bytes $start-${payload.size - 1}/${payload.size}"))
            .andExpect(content().bytes(payload.copyOfRange(start, payload.size)))
    }

    private fun sha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun sha256(payloads: List<ByteArray>): String {
        val digest = MessageDigest.getInstance("SHA-256")
        payloads.forEach { digest.update(it) }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
