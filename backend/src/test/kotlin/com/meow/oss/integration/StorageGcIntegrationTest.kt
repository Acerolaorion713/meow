package com.meow.oss.integration

import com.meow.auth.enums.UserRole
import com.meow.oss.mapper.MultipartUploadMapper
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDateTime
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.mock.web.MockMultipartFile
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@Tag("ci")
class StorageGcIntegrationTest : StorageIntegrationTestSupport() {

    @Autowired
    private lateinit var multipartUploadMapper: MultipartUploadMapper

    @BeforeEach
    fun beforeEach() {
        cleanStorageDirectories()
    }

    @AfterEach
    fun afterEach() {
        cleanStorageDirectories()
    }

    @Test
    fun shouldCleanupExpiredMultipartUploads() {
        val accessToken = createAccessToken("storage_admin_gc", UserRole.ADMIN)
        val key = "gc/expired.bin"
        val writeToken = createWriteToken(accessToken, "public", key)
        val payload = "abc".toByteArray()
        val totalSize = payload.size.toLong()
        val fileHash = sha256Hex(payload)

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

        val part = MockMultipartFile("file", "part-1", MediaType.APPLICATION_OCTET_STREAM_VALUE, payload)
        mockMvc.perform(
            multipart("/file/public/$key")
                .file(part)
                .with { request -> request.method = "PUT"; request }
                .param("uploadId", uploadId)
                .param("partNumber", "1")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isOk)

        multipartUploadMapper.updateExpiresAt(uploadId, LocalDateTime.now().minusMinutes(10))

        mockMvc.perform(
            post("/api/storage/admin/gc")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken)),
        ).andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(0))
            .andExpect(jsonPath("$.data.expiredUploads").value(1))

        assertThat(multipartUploadMapper.findByUploadId(uploadId)).isNull()
        assertThat(Files.exists(partPath(sha256Hex(payload)))).isFalse()
    }

    private fun partPath(partHash: String): Path {
        val level1 = partHash.substring(0, 2)
        val level2 = partHash.substring(2, 4)
        return Path.of(storageBasePath, "parts", level1, level2, partHash)
    }
}
