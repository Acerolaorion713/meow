package com.meow.oss.controller

import com.fasterxml.jackson.databind.ObjectMapper
import com.meow.common.exception.ErrorCode
import com.meow.oss.entity.ObjectMetaData
import com.meow.oss.service.StorageService
import com.meow.security.jwt.JwtTokenProvider
import java.io.ByteArrayInputStream
import java.nio.file.Files
import java.time.LocalDateTime
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.anyLong
import org.mockito.ArgumentMatchers.anyString
import org.mockito.BDDMockito.given
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.mock.mockito.MockBean
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.mock.web.MockMultipartFile
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.header
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.request
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
@Tag("ci")
class StorageControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var objectMapper: ObjectMapper

    @MockBean
    private lateinit var storageService: StorageService

    @MockBean
    private lateinit var jwtTokenProvider: JwtTokenProvider

    @Test
    fun shouldCreateWriteToken() {
        given(storageService.createWriteToken("public", "a/b/c.txt", 300)).willReturn("token-1" to 1234567890L)

        mockMvc.perform(
            post("/api/storage/token/write")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        mapOf(
                            "bucket" to "public",
                            "key" to "a/b/c.txt",
                            "expireSeconds" to 300,
                        ),
                    ),
                ),
        ).andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(0))
            .andExpect(jsonPath("$.data.token").value("token-1"))
            .andExpect(jsonPath("$.data.expires").value(1234567890L))
    }

    @Test
    fun shouldCreateWriteTokenByS3StyleEndpoint() {
        given(storageService.createWriteToken("public", "a/b/c.txt", 300)).willReturn("token-2" to 1234567999L)

        mockMvc.perform(
            post("/file/public/a/b/c.txt")
                .param("tokenWrite", "1")
                .param("expireSeconds", "300"),
        ).andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(0))
            .andExpect(jsonPath("$.data.token").value("token-2"))
            .andExpect(jsonPath("$.data.expires").value(1234567999L))
    }

    @Test
    fun shouldCreateReadSignByS3StyleEndpoint() {
        given(storageService.createReadSignature("private", "docs/private.txt", 300)).willReturn("sign-abc" to 2233445566L)

        mockMvc.perform(
            post("/file/private/docs/private.txt")
                .param("signRead", "1")
                .param("expireSeconds", "300"),
        ).andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(0))
            .andExpect(jsonPath("$.data.sign").value("sign-abc"))
            .andExpect(jsonPath("$.data.expires").value(2233445566L))
            .andExpect(jsonPath("$.data.url").value(org.hamcrest.Matchers.containsString("/file/private/docs/private.txt")))
    }

    @Test
    fun shouldUploadObjectWithMultipartFile() {
        given(
            storageService.putObject(anyString(), anyString(), anyInputStream(), anyString(), anyLong()),
        ).willReturn("docs/hello.txt")

        val file = MockMultipartFile(
            "file",
            "hello.txt",
            MediaType.TEXT_PLAIN_VALUE,
            "hello".toByteArray(),
        )

        mockMvc.perform(
            multipart("/file/public/docs/hello.txt")
                .file(file)
                .with { request ->
                    request.method = "PUT"
                    request
                }
                .header("X-Write-Token", "test-token"),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(0))
            .andExpect(jsonPath("$.data.key").value("docs/hello.txt"))
            .andExpect(jsonPath("$.data.url").value(org.hamcrest.Matchers.containsString("/file/public/docs/hello.txt")))
    }

    @Test
    fun shouldReturnObjectMeta() {
        val key = "docs/meta.txt"
        given(storageService.getObjectMeta("public", key)).willReturn(
            ObjectMetaData(
                bucketName = "public",
                objectKey = key,
                physicalPath = "/tmp/$key",
                fileHash = "a".repeat(64),
                mimeType = "text/plain",
                size = 11,
                createdAt = LocalDateTime.of(2026, 4, 17, 12, 0, 0),
            ),
        )

        mockMvc.perform(get("/file/public/$key").param("meta", "1"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(0))
            .andExpect(jsonPath("$.data.key").value(key))
            .andExpect(jsonPath("$.data.size").value(11))
            .andExpect(jsonPath("$.data.mimeType").value("text/plain"))
            .andExpect(jsonPath("$.data.fileHash").value("a".repeat(64)))
    }

    @Test
    fun shouldSupportRangeDownload() {
        val key = "docs/range.txt"
        val file = Files.createTempFile("storage-controller-test-", ".txt")
        Files.writeString(file, "hello-storage")

        given(storageService.getObjectMeta("public", key)).willReturn(
            ObjectMetaData(
                bucketName = "public",
                objectKey = key,
                physicalPath = file.toString(),
                fileHash = "b".repeat(64),
                mimeType = "text/plain",
                size = Files.size(file),
                createdAt = LocalDateTime.now(),
            ),
        )
        given(storageService.getObjectPath("public", key)).willReturn(file)

        val result = mockMvc.perform(
            get("/file/public/$key")
                .header(HttpHeaders.RANGE, "bytes=0-4"),
        ).andExpect(request().asyncStarted())
            .andReturn()

        mockMvc.perform(asyncDispatch(result))
            .andExpect(status().isPartialContent)
            .andExpect(header().string(HttpHeaders.ACCEPT_RANGES, "bytes"))
            .andExpect(header().string(HttpHeaders.CONTENT_RANGE, "bytes 0-4/${Files.size(file)}"))
            .andExpect(content().string("hello"))

        Files.deleteIfExists(file)
    }

    @Test
    fun shouldDeleteObject() {
        val key = "docs/delete.txt"
        mockMvc.perform(
            delete("/file/public/$key")
                .header("X-Write-Token", "test-token"),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(0))
    }

    @Test
    fun shouldRejectPrivateReadWithoutSignature() {
        mockMvc.perform(get("/file/private/docs/private.txt"))
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value(ErrorCode.UNAUTHORIZED.code))
    }

    private fun anyInputStream(): java.io.InputStream {
        any(java.io.InputStream::class.java)
        return ByteArrayInputStream(byteArrayOf())
    }
}
