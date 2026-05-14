package com.meow.oss.integration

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
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.header
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.request
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@Tag("ci")
class StorageRangeIntegrationTest : StorageIntegrationTestSupport() {

    @BeforeEach
    fun beforeEach() {
        cleanStorageDirectories()
    }

    @AfterEach
    fun afterEach() {
        cleanStorageDirectories()
    }

    @Test
    fun shouldSupportOpenEndedAndSuffixRangeRequests() {
        val accessToken = createAccessToken("storage_user_range")
        val key = "range/open-ended.txt"
        val writeToken = createWriteToken(accessToken, "public", key)

        val payload = "hello-storage"
        val uploadFile = MockMultipartFile("file", "open-ended.txt", MediaType.TEXT_PLAIN_VALUE, payload.toByteArray())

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

        val openEndedResult = mockMvc.perform(
            get("/file/public/$key")
                .header(HttpHeaders.RANGE, "bytes=6-"),
        ).andExpect(request().asyncStarted())
            .andReturn()

        mockMvc.perform(asyncDispatch(openEndedResult))
            .andExpect(status().isPartialContent)
            .andExpect(header().string(HttpHeaders.CONTENT_RANGE, "bytes 6-12/${payload.length}"))
            .andExpect(content().string("storage"))

        val suffixResult = mockMvc.perform(
            get("/file/public/$key")
                .header(HttpHeaders.RANGE, "bytes=-5"),
        ).andExpect(request().asyncStarted())
            .andReturn()

        mockMvc.perform(asyncDispatch(suffixResult))
            .andExpect(status().isPartialContent)
            .andExpect(header().string(HttpHeaders.CONTENT_RANGE, "bytes 8-12/${payload.length}"))
            .andExpect(content().string("orage"))
    }

    @Test
    fun shouldRejectInvalidOrUnsatisfiableRange() {
        val accessToken = createAccessToken("storage_user_invalid_range")
        val key = "range/invalid.txt"
        val writeToken = createWriteToken(accessToken, "public", key)

        val uploadFile = MockMultipartFile("file", "invalid.txt", MediaType.TEXT_PLAIN_VALUE, "hello-storage".toByteArray())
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

        mockMvc.perform(get("/file/public/$key").header(HttpHeaders.RANGE, "bytes=100-50"))
            .andExpect(status().isRequestedRangeNotSatisfiable)
            .andExpect(header().string(HttpHeaders.ACCEPT_RANGES, "bytes"))

        mockMvc.perform(get("/file/public/$key").header(HttpHeaders.RANGE, "bytes=999-1000"))
            .andExpect(status().isRequestedRangeNotSatisfiable)
            .andExpect(header().string(HttpHeaders.ACCEPT_RANGES, "bytes"))

        mockMvc.perform(get("/file/public/$key").header(HttpHeaders.RANGE, "bytes=abc"))
            .andExpect(status().isRequestedRangeNotSatisfiable)
            .andExpect(header().string(HttpHeaders.ACCEPT_RANGES, "bytes"))

        val oversizedRangeResult = mockMvc.perform(
            get("/file/public/$key")
                .header(HttpHeaders.RANGE, "bytes=0-999999"),
        ).andExpect(request().asyncStarted())
            .andReturn()

        mockMvc.perform(asyncDispatch(oversizedRangeResult))
            .andExpect(status().isPartialContent)
            .andExpect(header().string(HttpHeaders.CONTENT_RANGE, "bytes 0-12/13"))
            .andExpect(content().string("hello-storage"))

        val multiRangeResult = mockMvc.perform(
            get("/file/public/$key")
                .header(HttpHeaders.RANGE, "bytes=0-1,3-4"),
        ).andExpect(request().asyncStarted())
            .andReturn()

        mockMvc.perform(asyncDispatch(multiRangeResult))
            .andExpect(status().isPartialContent)
            .andExpect(header().string(HttpHeaders.CONTENT_RANGE, "bytes 0-1/13"))
            .andExpect(content().string("he"))
    }
}
