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
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.request
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@Tag("ci")
class StorageDedupeIntegrationTest : StorageIntegrationTestSupport() {

    @BeforeEach
    fun beforeEach() {
        cleanStorageDirectories()
    }

    @AfterEach
    fun afterEach() {
        cleanStorageDirectories()
    }

    @Test
    fun shouldDeduplicatePhysicalFileForSameContent() {
        val accessToken = createAccessToken("storage_user_dedupe")
        val key1 = "docs/dedupe-a.txt"
        val key2 = "docs/dedupe-b.txt"
        val writeToken1 = createWriteToken(accessToken, "public", key1)
        val writeToken2 = createWriteToken(accessToken, "public", key2)
        val content = "dedupe-same-content"

        val file1 = MockMultipartFile("file", "a.txt", MediaType.TEXT_PLAIN_VALUE, content.toByteArray())
        val file2 = MockMultipartFile("file", "b.txt", MediaType.TEXT_PLAIN_VALUE, content.toByteArray())

        mockMvc.perform(
            multipart("/file/public/$key1")
                .file(file1)
                .with { request -> request.method = "PUT"; request }
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken1),
        ).andExpect(status().isOk)

        mockMvc.perform(
            multipart("/file/public/$key2")
                .file(file2)
                .with { request -> request.method = "PUT"; request }
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken2),
        ).andExpect(status().isOk)

        val meta1 = objectMetaDataMapper.findByBucketAndKey("public", key1)
        val meta2 = objectMetaDataMapper.findByBucketAndKey("public", key2)

        assertThat(meta1).isNotNull
        assertThat(meta2).isNotNull
        assertThat(meta1!!.fileHash).isEqualTo(meta2!!.fileHash)
        assertThat(meta1.physicalPath).isEqualTo(meta2.physicalPath)
        assertThat(Path.of(meta1.physicalPath).fileName.toString()).matches("^[a-f0-9]{64}$")
        assertThat(Files.exists(Path.of(meta1.physicalPath))).isTrue()
    }

    @Test
    fun shouldDeletePhysicalFileOnlyAfterLastReferenceRemoved() {
        val accessToken = createAccessToken("storage_user_ref")
        val key1 = "docs/ref-a.txt"
        val key2 = "docs/ref-b.txt"
        val writeToken1 = createWriteToken(accessToken, "public", key1)
        val writeToken2 = createWriteToken(accessToken, "public", key2)
        val deleteToken1 = createWriteToken(accessToken, "public", key1, "oss:DeleteObject")
        val deleteToken2 = createWriteToken(accessToken, "public", key2, "oss:DeleteObject")
        val content = "shared-reference-content"

        val file1 = MockMultipartFile("file", "ref-a.txt", MediaType.TEXT_PLAIN_VALUE, content.toByteArray())
        val file2 = MockMultipartFile("file", "ref-b.txt", MediaType.TEXT_PLAIN_VALUE, content.toByteArray())

        mockMvc.perform(
            multipart("/file/public/$key1")
                .file(file1)
                .with { request -> request.method = "PUT"; request }
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken1),
        ).andExpect(status().isOk)

        mockMvc.perform(
            multipart("/file/public/$key2")
                .file(file2)
                .with { request -> request.method = "PUT"; request }
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken2),
        ).andExpect(status().isOk)

        val sharedMeta = objectMetaDataMapper.findByBucketAndKey("public", key1)
        val sharedPath = Path.of(sharedMeta!!.physicalPath)
        assertThat(Files.exists(sharedPath)).isTrue()

        mockMvc.perform(
            delete("/file/public/$key1")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", deleteToken1),
        ).andExpect(status().isOk)

        assertThat(Files.exists(sharedPath)).isTrue()

        val downloadResult = mockMvc.perform(get("/file/public/$key2"))
            .andExpect(request().asyncStarted())
            .andReturn()

        mockMvc.perform(asyncDispatch(downloadResult))
            .andExpect(status().isOk)
            .andExpect(content().string(content))

        mockMvc.perform(
            delete("/file/public/$key2")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", deleteToken2),
        ).andExpect(status().isOk)

        assertThat(Files.exists(sharedPath)).isFalse()
    }

    @Test
    fun shouldRetainOldPhysicalFileWhenOverwritingSharedKeyReference() {
        val accessToken = createAccessToken("storage_user_shared_overwrite")
        val keyA = "docs/shared-a.txt"
        val keyB = "docs/shared-b.txt"
        val tokenA = createWriteToken(accessToken, "public", keyA)
        val tokenB = createWriteToken(accessToken, "public", keyB)

        val sameContentA = MockMultipartFile("file", "a.txt", MediaType.TEXT_PLAIN_VALUE, "same-content".toByteArray())
        val sameContentB = MockMultipartFile("file", "b.txt", MediaType.TEXT_PLAIN_VALUE, "same-content".toByteArray())

        mockMvc.perform(
            multipart("/file/public/$keyA")
                .file(sameContentA)
                .with { request -> request.method = "PUT"; request }
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", tokenA),
        ).andExpect(status().isOk)

        mockMvc.perform(
            multipart("/file/public/$keyB")
                .file(sameContentB)
                .with { request -> request.method = "PUT"; request }
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", tokenB),
        ).andExpect(status().isOk)

        val sharedPath = Path.of(objectMetaDataMapper.findByBucketAndKey("public", keyA)!!.physicalPath)
        assertThat(Files.exists(sharedPath)).isTrue()

        val newContentA = MockMultipartFile("file", "a-new.txt", MediaType.TEXT_PLAIN_VALUE, "new-content-a".toByteArray())
        mockMvc.perform(
            multipart("/file/public/$keyA")
                .file(newContentA)
                .with { request -> request.method = "PUT"; request }
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", tokenA),
        ).andExpect(status().isOk)

        assertThat(Files.exists(sharedPath)).isTrue()

        val downloadB = mockMvc.perform(get("/file/public/$keyB"))
            .andExpect(request().asyncStarted())
            .andReturn()

        mockMvc.perform(asyncDispatch(downloadB))
            .andExpect(status().isOk)
            .andExpect(content().string("same-content"))
    }
}
