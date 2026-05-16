package com.meow.oss.integration

import com.meow.common.exception.ErrorCode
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
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.header
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.request
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@Tag("ci")
class StorageUploadDownloadIntegrationTest : StorageIntegrationTestSupport() {

    @BeforeEach
    fun beforeEach() {
        cleanStorageDirectories()
    }

    @AfterEach
    fun afterEach() {
        cleanStorageDirectories()
    }

    @Test
    fun shouldUploadObjectAndSupportRangeDownload() {
        val accessToken = createAccessToken("storage_user_upload")
        val key = "images/hello.txt"
        val writeToken = createWriteToken(accessToken, "public", key)

        val payload = "hello-storage"
        val uploadFile = MockMultipartFile("file", "hello.txt", MediaType.TEXT_PLAIN_VALUE, payload.toByteArray())

        mockMvc.perform(
            multipart("/file/public/$key")
                .file(uploadFile)
                .with { request ->
                    request.method = "PUT"
                    request
                }
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(0))
            .andExpect(jsonPath("$.data.key").value(key))

        mockMvc.perform(get("/file/public/$key").param("meta", "1"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.key").value(key))
            .andExpect(jsonPath("$.data.size").value(payload.length))

        val fullDownloadResult = mockMvc.perform(get("/file/public/$key"))
            .andExpect(request().asyncStarted())
            .andReturn()

        mockMvc.perform(asyncDispatch(fullDownloadResult))
            .andExpect(status().isOk)
            .andExpect(header().string(HttpHeaders.ACCEPT_RANGES, "bytes"))
            .andExpect(content().string(payload))

        val rangeDownloadResult = mockMvc.perform(
            get("/file/public/$key")
                .header(HttpHeaders.RANGE, "bytes=0-4"),
        ).andExpect(request().asyncStarted())
            .andReturn()

        mockMvc.perform(asyncDispatch(rangeDownloadResult))
            .andExpect(status().isPartialContent)
            .andExpect(header().string(HttpHeaders.ACCEPT_RANGES, "bytes"))
            .andExpect(header().string(HttpHeaders.CONTENT_RANGE, "bytes 0-4/${payload.length}"))
            .andExpect(content().string("hello"))
    }

    @Test
    fun shouldHandleZeroByteObjectUploadDownloadAndDedupe() {
        val accessToken = createAccessToken("storage_user_zero")
        val key1 = "zero/empty-a.bin"
        val key2 = "zero/empty-b.bin"
        val writeToken1 = createWriteToken(accessToken, "public", key1)
        val writeToken2 = createWriteToken(accessToken, "public", key2)

        val emptyFile1 = MockMultipartFile("file", "empty-a.bin", MediaType.APPLICATION_OCTET_STREAM_VALUE, byteArrayOf())
        val emptyFile2 = MockMultipartFile("file", "empty-b.bin", MediaType.APPLICATION_OCTET_STREAM_VALUE, byteArrayOf())

        mockMvc.perform(
            multipart("/file/public/$key1")
                .file(emptyFile1)
                .with { request ->
                    request.method = "PUT"
                    request
                }
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken1),
        ).andExpect(status().isOk)

        mockMvc.perform(
            multipart("/file/public/$key2")
                .file(emptyFile2)
                .with { request ->
                    request.method = "PUT"
                    request
                }
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken2),
        ).andExpect(status().isOk)

        mockMvc.perform(get("/file/public/$key1").param("meta", "1"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.size").value(0))

        val downloadResult = mockMvc.perform(get("/file/public/$key1"))
            .andExpect(request().asyncStarted())
            .andReturn()

        mockMvc.perform(asyncDispatch(downloadResult))
            .andExpect(status().isOk)
            .andExpect(content().string(""))

        val meta1 = objectMetaDataMapper.findByBucketAndKey("public", key1)
        val meta2 = objectMetaDataMapper.findByBucketAndKey("public", key2)
        org.assertj.core.api.Assertions.assertThat(meta1).isNotNull
        org.assertj.core.api.Assertions.assertThat(meta2).isNotNull
        org.assertj.core.api.Assertions.assertThat(meta1!!.fileHash).isEqualTo(meta2!!.fileHash)
        org.assertj.core.api.Assertions.assertThat(meta1.physicalPath).isEqualTo(meta2.physicalPath)
    }

    @Test
    fun shouldReturnNotFoundWhenObjectDoesNotExist() {
        val accessToken = createAccessToken("storage_user_missing")
        val missingPublicKey = "missing/not-found.txt"

        mockMvc.perform(get("/file/public/$missingPublicKey"))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value(ErrorCode.STORAGE_OBJECT_NOT_FOUND.code))

        mockMvc.perform(get("/file/public/$missingPublicKey").param("meta", "1"))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value(ErrorCode.STORAGE_OBJECT_NOT_FOUND.code))

        val writeToken = createWriteToken(accessToken, "public", missingPublicKey, "oss:DeleteObject")
        mockMvc.perform(
            delete("/file/public/$missingPublicKey")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value(ErrorCode.STORAGE_OBJECT_NOT_FOUND.code))

        val missingPrivateKey = "missing/private-not-found.txt"
        val (expires, sign) = createReadSignature(accessToken, "private", missingPrivateKey)
        mockMvc.perform(
            get("/file/private/$missingPrivateKey")
                .param("expires", expires.toString())
                .param("sign", sign),
        ).andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value(ErrorCode.STORAGE_OBJECT_NOT_FOUND.code))
    }
}
