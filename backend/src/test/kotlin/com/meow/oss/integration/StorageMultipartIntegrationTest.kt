package com.meow.oss.integration

import com.meow.common.exception.ErrorCode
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
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.request
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@Tag("ci")
class StorageMultipartIntegrationTest : StorageIntegrationTestSupport() {

    @BeforeEach
    fun beforeEach() {
        cleanStorageDirectories()
    }

    @AfterEach
    fun afterEach() {
        cleanStorageDirectories()
    }

    @Test
    fun shouldCompleteMultipartUploadFlow() {
        val accessToken = createAccessToken("storage_user_multipart")
        val key = "video/demo-video.mp4"
        val writeToken = createWriteToken(accessToken, "public", key)

        val initiateResult = mockMvc.perform(
            post("/file/public/$key")
                .param("uploads", "1")
                .param("contentType", "video/mp4")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(0))
            .andExpect(jsonPath("$.data.uploadId").isNotEmpty)
            .andReturn()

        val uploadId = jsonTestUtil.readTree(initiateResult.response.contentAsString).path("data").path("uploadId").asText()

        val part1 = MockMultipartFile("file", "part1", MediaType.APPLICATION_OCTET_STREAM_VALUE, "abc".toByteArray())
        val part2 = MockMultipartFile("file", "part2", MediaType.APPLICATION_OCTET_STREAM_VALUE, "defg".toByteArray())

        mockMvc.perform(
            multipart("/file/public/$key")
                .file(part1)
                .with { request -> request.method = "PUT"; request }
                .param("uploadId", uploadId)
                .param("partNumber", "1")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(0))

        mockMvc.perform(
            multipart("/file/public/$key")
                .file(part2)
                .with { request -> request.method = "PUT"; request }
                .param("uploadId", uploadId)
                .param("partNumber", "2")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(0))

        mockMvc.perform(
            post("/file/public/$key")
                .param("uploadId", uploadId)
                .param("complete", "1")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(0))

        val downloadResult = mockMvc.perform(get("/file/public/$key"))
            .andExpect(request().asyncStarted())
            .andReturn()

        mockMvc.perform(asyncDispatch(downloadResult))
            .andExpect(status().isOk)
            .andExpect(content().string("abcdefg"))
    }

    @Test
    fun shouldFailCompleteWhenPartChecksumCorrupted() {
        val accessToken = createAccessToken("storage_user_checksum")
        val key = "video/checksum.mp4"
        val writeToken = createWriteToken(accessToken, "public", key)

        val initiateResult = mockMvc.perform(
            post("/file/public/$key")
                .param("uploads", "1")
                .param("contentType", "video/mp4")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isOk)
            .andReturn()

        val uploadId = jsonTestUtil.readTree(initiateResult.response.contentAsString).path("data").path("uploadId").asText()

        val part1 = MockMultipartFile("file", "part1", MediaType.APPLICATION_OCTET_STREAM_VALUE, "checksum-data".toByteArray())
        mockMvc.perform(
            multipart("/file/public/$key")
                .file(part1)
                .with { request -> request.method = "PUT"; request }
                .param("uploadId", uploadId)
                .param("partNumber", "1")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isOk)

        val checksumFile = Path.of(storageTempPath, uploadId, "part-000001.sha256")
        assertThat(Files.exists(checksumFile)).isTrue()
        Files.writeString(checksumFile, "deadbeef")

        mockMvc.perform(
            post("/file/public/$key")
                .param("uploadId", uploadId)
                .param("complete", "1")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ErrorCode.STORAGE_MULTIPART_INCOMPLETE.code))
    }

    @Test
    fun shouldFailCompleteWhenMultipartPartMissing() {
        val accessToken = createAccessToken("storage_user_missing_part")
        val key = "video/missing-part.mp4"
        val writeToken = createWriteToken(accessToken, "public", key)

        val initiateResult = mockMvc.perform(
            post("/file/public/$key")
                .param("uploads", "1")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isOk)
            .andReturn()
        val uploadId = jsonTestUtil.readTree(initiateResult.response.contentAsString).path("data").path("uploadId").asText()

        val part1 = MockMultipartFile("file", "part1", MediaType.APPLICATION_OCTET_STREAM_VALUE, "abc".toByteArray())
        val part3 = MockMultipartFile("file", "part3", MediaType.APPLICATION_OCTET_STREAM_VALUE, "xyz".toByteArray())

        mockMvc.perform(
            multipart("/file/public/$key")
                .file(part1)
                .with { request -> request.method = "PUT"; request }
                .param("uploadId", uploadId)
                .param("partNumber", "1")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isOk)

        mockMvc.perform(
            multipart("/file/public/$key")
                .file(part3)
                .with { request -> request.method = "PUT"; request }
                .param("uploadId", uploadId)
                .param("partNumber", "3")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isOk)

        mockMvc.perform(
            post("/file/public/$key")
                .param("uploadId", uploadId)
                .param("complete", "1")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ErrorCode.STORAGE_MULTIPART_INCOMPLETE.code))

        val uploadDir = Path.of(storageTempPath, uploadId)
        assertThat(Files.exists(uploadDir)).isTrue()
    }

    @Test
    fun shouldRejectInvalidPartNumberAndSupportDuplicatePartOverwrite() {
        val accessToken = createAccessToken("storage_user_part_number")
        val key = "video/part-number.mp4"
        val writeToken = createWriteToken(accessToken, "public", key)

        val initiateResult = mockMvc.perform(
            post("/file/public/$key")
                .param("uploads", "1")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isOk)
            .andReturn()
        val uploadId = jsonTestUtil.readTree(initiateResult.response.contentAsString).path("data").path("uploadId").asText()

        val part = MockMultipartFile("file", "part", MediaType.APPLICATION_OCTET_STREAM_VALUE, "data".toByteArray())

        mockMvc.perform(
            multipart("/file/public/$key")
                .file(part)
                .with { request -> request.method = "PUT"; request }
                .param("uploadId", uploadId)
                .param("partNumber", "0")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ErrorCode.STORAGE_PART_INVALID.code))

        mockMvc.perform(
            multipart("/file/public/$key")
                .file(part)
                .with { request -> request.method = "PUT"; request }
                .param("uploadId", uploadId)
                .param("partNumber", "-1")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ErrorCode.STORAGE_PART_INVALID.code))

        mockMvc.perform(
            multipart("/file/public/$key")
                .file(part)
                .with { request -> request.method = "PUT"; request }
                .param("uploadId", uploadId)
                .param("partNumber", "abc")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ErrorCode.BAD_REQUEST.code))

        val first = MockMultipartFile("file", "part", MediaType.APPLICATION_OCTET_STREAM_VALUE, "abc".toByteArray())
        val second = MockMultipartFile("file", "part", MediaType.APPLICATION_OCTET_STREAM_VALUE, "xyz".toByteArray())

        mockMvc.perform(
            multipart("/file/public/$key")
                .file(first)
                .with { request -> request.method = "PUT"; request }
                .param("uploadId", uploadId)
                .param("partNumber", "1")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isOk)

        mockMvc.perform(
            multipart("/file/public/$key")
                .file(second)
                .with { request -> request.method = "PUT"; request }
                .param("uploadId", uploadId)
                .param("partNumber", "1")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isOk)

        mockMvc.perform(
            post("/file/public/$key")
                .param("uploadId", uploadId)
                .param("complete", "1")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isOk)

        val downloadResult = mockMvc.perform(get("/file/public/$key"))
            .andExpect(request().asyncStarted())
            .andReturn()
        mockMvc.perform(asyncDispatch(downloadResult))
            .andExpect(status().isOk)
            .andExpect(content().string("xyz"))
    }

    @Test
    fun shouldHandleUploadIdLifecycleAndTempCleanup() {
        val accessToken = createAccessToken("storage_user_lifecycle")
        val key = "video/lifecycle.mp4"
        val writeToken = createWriteToken(accessToken, "public", key)

        mockMvc.perform(
            multipart("/file/public/$key")
                .file(MockMultipartFile("file", "part", MediaType.APPLICATION_OCTET_STREAM_VALUE, "x".toByteArray()))
                .with { request -> request.method = "PUT"; request }
                .param("uploadId", "missing-upload-id")
                .param("partNumber", "1")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value(ErrorCode.STORAGE_UPLOAD_NOT_FOUND.code))

        val initiateResult = mockMvc.perform(
            post("/file/public/$key")
                .param("uploads", "1")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isOk)
            .andReturn()
        val uploadId = jsonTestUtil.readTree(initiateResult.response.contentAsString).path("data").path("uploadId").asText()
        val uploadDir = Path.of(storageTempPath, uploadId)
        assertThat(Files.exists(uploadDir)).isTrue()

        val partFile = MockMultipartFile("file", "part", MediaType.APPLICATION_OCTET_STREAM_VALUE, "lifecycle".toByteArray())
        mockMvc.perform(
            multipart("/file/public/$key")
                .file(partFile)
                .with { request -> request.method = "PUT"; request }
                .param("uploadId", uploadId)
                .param("partNumber", "1")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isOk)

        mockMvc.perform(
            post("/file/public/$key")
                .param("uploadId", uploadId)
                .param("complete", "1")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isOk)

        assertThat(Files.exists(uploadDir)).isFalse()

        mockMvc.perform(
            multipart("/file/public/$key")
                .file(partFile)
                .with { request -> request.method = "PUT"; request }
                .param("uploadId", uploadId)
                .param("partNumber", "2")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value(ErrorCode.STORAGE_UPLOAD_NOT_FOUND.code))

        mockMvc.perform(
            post("/file/public/$key")
                .param("uploadId", uploadId)
                .param("complete", "1")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value(ErrorCode.STORAGE_UPLOAD_NOT_FOUND.code))
    }

    @Test
    fun shouldRejectPartNumberExceedingMaxLimit() {
        val accessToken = createAccessToken("storage_user_max_part")
        val key = "video/max-part.mp4"
        val writeToken = createWriteToken(accessToken, "public", key)

        val initiateResult = mockMvc.perform(
            post("/file/public/$key")
                .param("uploads", "1")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isOk)
            .andReturn()

        val uploadId = jsonTestUtil.readTree(initiateResult.response.contentAsString).path("data").path("uploadId").asText()
        val part = MockMultipartFile("file", "part", MediaType.APPLICATION_OCTET_STREAM_VALUE, "data".toByteArray())

        // 测试 partNumber = 10001 (超过 10000 的硬性限制)
        mockMvc.perform(
            multipart("/file/public/$key")
                .file(part)
                .with { request -> request.method = "PUT"; request }
                .param("uploadId", uploadId)
                .param("partNumber", "10001")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ErrorCode.STORAGE_PART_INVALID.code))
    }

    @Test
    fun shouldRejectCompleteWhenIntermediatePartTooSmall() {
        val accessToken = createAccessToken("storage_user_min_part")
        val key = "video/min-part.mp4"
        val writeToken = createWriteToken(accessToken, "public", key)

        val initiateResult = mockMvc.perform(
            post("/file/public/$key")
                .param("uploads", "1")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isOk)
            .andReturn()
        val uploadId = jsonTestUtil.readTree(initiateResult.response.contentAsString).path("data").path("uploadId").asText()

        // 模拟攻击者：故意传入一个 0 字节的中间分片。
        // 在测试基类中 meow.storage.local.multipart-min-part-size 被覆写为 1 字节
        // 因此，0 字节的小分片在 Complete 阶段必须被拦截。
        val emptyPart = MockMultipartFile("file", "part1", MediaType.APPLICATION_OCTET_STREAM_VALUE, ByteArray(0))
        val finalPart = MockMultipartFile("file", "part2", MediaType.APPLICATION_OCTET_STREAM_VALUE, "valid-end".toByteArray())

        // UploadPart 阶段会接收这个小分片（符合 S3 标准）
        arrayOf(emptyPart to "1", finalPart to "2").forEach { (file, num) ->
            mockMvc.perform(
                multipart("/file/public/$key").file(file).with { it.method = "PUT"; it }
                    .param("uploadId", uploadId).param("partNumber", num)
                    .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                    .header("X-Write-Token", writeToken),
            ).andExpect(status().isOk)
        }

        // Complete 阶段必须识别并拒绝中间的小分片
        mockMvc.perform(
            post("/file/public/$key").param("uploadId", uploadId).param("complete", "1")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ErrorCode.STORAGE_PART_TOO_SMALL.code))
    }
}
