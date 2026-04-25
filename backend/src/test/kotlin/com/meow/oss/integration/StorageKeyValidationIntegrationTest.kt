package com.meow.oss.integration

import com.meow.common.exception.ErrorCode
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.mock.web.MockMultipartFile
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@Tag("ci")
class StorageKeyValidationIntegrationTest : StorageIntegrationTestSupport() {

    @BeforeEach
    fun beforeEach() {
        cleanStorageDirectories()
    }

    @AfterEach
    fun afterEach() {
        cleanStorageDirectories()
    }

    @Test
    fun shouldRejectInvalidObjectKeyOrPathTraversalKey() {
        val accessToken = createAccessToken("storage_user_key_validation")

        mockMvc.perform(
            post("/file/public/%2e%2e/evil.txt")
                .param("tokenWrite", "1")
                .param("expireSeconds", "300")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken)),
        ).andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ErrorCode.BAD_REQUEST.code))

        mockMvc.perform(
            post("/file/public/a/../../b.txt")
                .param("tokenWrite", "1")
                .param("expireSeconds", "300")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken)),
        ).andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ErrorCode.BAD_REQUEST.code))

        mockMvc.perform(
            post("/file/public/a//b.txt")
                .param("tokenWrite", "1")
                .param("expireSeconds", "300")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken)),
        ).andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ErrorCode.BAD_REQUEST.code))

        mockMvc.perform(
            post("/file/public/%2e%2e/evil2.txt")
                .param("tokenWrite", "1")
                .param("expireSeconds", "300")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken)),
        ).andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ErrorCode.BAD_REQUEST.code))

        val chineseKey = "docs/中文 空格 1.txt"
        val chineseToken = createWriteToken(accessToken, "public", chineseKey)
        val specialFile = MockMultipartFile("file", "中文.txt", MediaType.TEXT_PLAIN_VALUE, "special-key".toByteArray())
        mockMvc.perform(
            multipart("/file/public/$chineseKey")
                .file(specialFile)
                .with { request -> request.method = "PUT"; request }
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", chineseToken),
        ).andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(0))
    }
}
