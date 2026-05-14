package com.meow.oss.integration

import java.nio.file.Files
import java.nio.file.Path
import org.assertj.core.api.Assertions.assertThat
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
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.request
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@Tag("ci")
class StorageMetadataIntegrationTest : StorageIntegrationTestSupport() {

    @BeforeEach
    fun beforeEach() {
        cleanStorageDirectories()
    }

    @AfterEach
    fun afterEach() {
        cleanStorageDirectories()
    }

    @Test
    fun shouldReplaceExistingObjectWhenUploadingSameKeyAgain() {
        val accessToken = createAccessToken("storage_user_replace")
        val key = "docs/replace.txt"
        val writeToken = createWriteToken(accessToken, "public", key)

        val fileV1 = MockMultipartFile("file", "replace.txt", MediaType.TEXT_PLAIN_VALUE, "first-content".toByteArray())
        val fileV2 = MockMultipartFile("file", "replace.txt", MediaType.TEXT_PLAIN_VALUE, "second-content-updated".toByteArray())

        mockMvc.perform(
            multipart("/file/public/$key")
                .file(fileV1)
                .with { request -> request.method = "PUT"; request }
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isOk)

        val oldMeta = objectMetaDataMapper.findByBucketAndKey("public", key)
        val oldPath = Path.of(oldMeta!!.physicalPath)
        val oldHash = oldMeta.fileHash
        assertThat(Files.exists(oldPath)).isTrue()

        mockMvc.perform(
            multipart("/file/public/$key")
                .file(fileV2)
                .with { request -> request.method = "PUT"; request }
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isOk)

        val newMeta = objectMetaDataMapper.findByBucketAndKey("public", key)
        assertThat(newMeta).isNotNull
        assertThat(newMeta!!.fileHash).isNotEqualTo(oldHash)
        assertThat(newMeta.size).isEqualTo("second-content-updated".length.toLong())

        val downloadResult = mockMvc.perform(get("/file/public/$key"))
            .andExpect(request().asyncStarted())
            .andReturn()

        mockMvc.perform(asyncDispatch(downloadResult))
            .andExpect(status().isOk)
            .andExpect(content().string("second-content-updated"))

        assertThat(Files.exists(oldPath)).isFalse()
    }

    @Test
    fun shouldHandleContentTypeMetadataFromRawAndMultipartRequests() {
        val accessToken = createAccessToken("storage_user_meta")

        val rawKey = "meta/raw-content-type.bin"
        val rawToken = createWriteToken(accessToken, "public", rawKey)
        mockMvc.perform(
            put("/file/public/$rawKey")
                .contentType("invalid-content-type")
                .content("raw-payload".toByteArray())
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", rawToken),
        ).andExpect(status().isOk)

        mockMvc.perform(get("/file/public/$rawKey").param("meta", "1"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.mimeType").value("invalid-content-type"))

        val multipartKey = "meta/empty-filename.txt"
        val multipartToken = createWriteToken(accessToken, "public", multipartKey)
        val emptyFilenameFile = MockMultipartFile("file", "", MediaType.TEXT_PLAIN_VALUE, "with-empty-filename".toByteArray())
        mockMvc.perform(
            multipart("/file/public/$multipartKey")
                .file(emptyFilenameFile)
                .with { request -> request.method = "PUT"; request }
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", multipartToken),
        ).andExpect(status().isOk)

        mockMvc.perform(get("/file/public/$multipartKey").param("meta", "1"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.mimeType").value(MediaType.TEXT_PLAIN_VALUE))
    }
}
