package com.meow.oss.controller

import com.fasterxml.jackson.databind.ObjectMapper
import com.meow.common.exception.ApiErrorCodes
import com.meow.oss.entity.ObjectMetaData
import com.meow.oss.security.OssInternalAccessFilter.Companion.MEOW_OSS_INTERNAL_ACCESS
import com.meow.oss.service.StorageService
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.time.LocalDateTime
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.anyLong
import org.mockito.ArgumentMatchers.anyString
import org.mockito.BDDMockito.given
import org.mockito.Mockito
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

    @Test
    fun shouldNotExposeWriteTokenSigningEndpoint() {
        mockMvc.perform(
            post("/file/public/a/b/c.txt")
                .param("tokenWrite", "1")
                .param("expireSeconds", "300"),
        ).andExpect(status().isNotFound)
    }

    @Test
    fun shouldNotExposeReadSignEndpoint() {
        mockMvc.perform(
            post("/file/private/docs/private.txt")
                .param("signRead", "1")
                .param("expireSeconds", "300"),
        ).andExpect(status().isNotFound)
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
            multipart("/internal/file/public/docs/hello.txt")
                .file(file)
                .with { request ->
                    request.method = "PUT"
                    request.setAttribute(MEOW_OSS_INTERNAL_ACCESS, true)
                    request
                }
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

        given(storageService.getObjectMeta("public", key)).willReturn(
            ObjectMetaData(
                bucketName = "public",
                objectKey = key,
                physicalPath = "/tmp/dummy",
                fileHash = "b".repeat(64),
                mimeType = "text/plain",
                size = 13,
                createdAt = LocalDateTime.now(),
            ),
        )

        Mockito.doAnswer { invocation ->
            val out = invocation.getArgument<OutputStream>(4)
            out.write("hello".toByteArray())
        }.`when`(storageService).writeObjectRange(
            anyString(), anyString(), anyLong(), anyLong(), anyOutputStream(),
        )

        val result = mockMvc.perform(
            get("/file/public/$key")
                .header(HttpHeaders.RANGE, "bytes=0-4"),
        ).andExpect(request().asyncStarted())
            .andReturn()

        mockMvc.perform(asyncDispatch(result))
            .andExpect(status().isPartialContent)
            .andExpect(header().string(HttpHeaders.ACCEPT_RANGES, "bytes"))
            .andExpect(header().string(HttpHeaders.CONTENT_RANGE, "bytes 0-4/13"))
            .andExpect(content().string("hello"))
    }

    @Test
    fun shouldDeleteObject() {
        val key = "docs/delete.txt"
        mockMvc.perform(
            delete("/internal/file/public/$key")
                .requestAttr(MEOW_OSS_INTERNAL_ACCESS, true),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(0))
        Mockito.verify(storageService).deleteObject("public", key)
    }

    @Test
    fun shouldRejectPrivateReadWithoutSignature() {
        mockMvc.perform(get("/file/private/docs/private.txt"))
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.ACCESS_TOKEN_MISSING))
    }

    @Test
    fun shouldAllowInternalPutWithoutWriteToken() {
        val key = "docs/internal.txt"
        val file = MockMultipartFile(
            "file",
            "internal.txt",
            MediaType.TEXT_PLAIN_VALUE,
            "internal".toByteArray(),
        )

        mockMvc.perform(
            multipart("/internal/file/private/$key")
                .file(file)
                .with { request ->
                    request.method = "PUT"
                    request.setAttribute(MEOW_OSS_INTERNAL_ACCESS, true)
                    request
                },
        ).andExpect(status().isOk)

        Mockito.verify(storageService).putObject(anyString(), anyString(), anyInputStream(), anyString(), anyLong())
    }

    @Test
    fun shouldAllowInternalGetPrivateWithoutReadSignature() {
        val key = "docs/internal-read.txt"
        given(storageService.getObjectMeta("private", key)).willReturn(
            ObjectMetaData(
                bucketName = "private",
                objectKey = key,
                physicalPath = "/tmp/internal",
                fileHash = "c".repeat(64),
                mimeType = "text/plain",
                size = 8,
                createdAt = LocalDateTime.now(),
            ),
        )
        Mockito.doAnswer { invocation ->
            val out = invocation.getArgument<OutputStream>(4)
            out.write("internal".toByteArray())
        }.`when`(storageService).writeObjectRange(anyString(), anyString(), anyLong(), anyLong(), anyOutputStream())

        val result = mockMvc.perform(
            get("/internal/file/private/$key")
                .requestAttr(MEOW_OSS_INTERNAL_ACCESS, true),
        ).andExpect(request().asyncStarted()).andReturn()

        mockMvc.perform(asyncDispatch(result))
            .andExpect(status().isOk)
            .andExpect(content().string("internal"))
    }

    private fun anyInputStream(): java.io.InputStream {
        any(java.io.InputStream::class.java)
        return ByteArrayInputStream(byteArrayOf())
    }

    private fun anyOutputStream(): OutputStream {
        any(OutputStream::class.java)
        return ByteArrayOutputStream()
    }
}
