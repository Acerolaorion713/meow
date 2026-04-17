package com.meow.oss.integration

import com.meow.auth.fixture.AuthTestDataFactory
import com.meow.common.exception.ErrorCode
import com.meow.common.fixture.TestUserFixture
import com.meow.common.support.JsonTestUtil
import com.meow.common.support.TestTokenHelper
import com.meow.common.util.TestSql
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.mock.web.MockMultipartFile
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.jdbc.Sql
import org.springframework.test.context.jdbc.Sql.ExecutionPhase
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.header
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.request
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.nio.file.Files
import java.nio.file.Path
import java.util.Comparator

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Sql(scripts = [TestSql.SCHEMA, TestSql.CLEANUP], executionPhase = ExecutionPhase.BEFORE_TEST_METHOD)
@Sql(scripts = [TestSql.CLEANUP], executionPhase = ExecutionPhase.AFTER_TEST_METHOD)
class StorageIntegrationTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var jsonTestUtil: JsonTestUtil

    @Autowired
    private lateinit var authTestDataFactory: AuthTestDataFactory

    @Autowired
    private lateinit var testTokenHelper: TestTokenHelper

    @Value("\${meow.storage.local.base-path}")
    private lateinit var storageBasePath: String

    @Value("\${meow.storage.local.temp-path}")
    private lateinit var storageTempPath: String

    @BeforeEach
    fun beforeEach() {
        cleanDirectory(Path.of(storageBasePath))
        cleanDirectory(Path.of(storageTempPath))
    }

    @AfterEach
    fun afterEach() {
        cleanDirectory(Path.of(storageBasePath))
        cleanDirectory(Path.of(storageTempPath))
    }

    @Test
    fun shouldUploadObjectAndSupportRangeDownload() {
        val user = authTestDataFactory.createUserWithPassword(
            username = "storage_user_1",
            nickname = "Storage User 1",
            email = "storage_user_1@example.com",
            password = TestUserFixture.DEFAULT_PASSWORD,
        )
        val accessToken = testTokenHelper.createAccessToken(user, 3600)

        val payload = "hello-storage"
        val uploadFile = MockMultipartFile(
            "file",
            "hello.txt",
            MediaType.TEXT_PLAIN_VALUE,
            payload.toByteArray(),
        )

        val uploadResult = mockMvc.perform(
            multipart("/api/storage/objects")
                .file(uploadFile)
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken)),
        ).andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(0))
            .andExpect(jsonPath("$.data.key").isNotEmpty)
            .andReturn()

        val uploadJson = jsonTestUtil.readTree(uploadResult.response.contentAsString)
        val key = uploadJson.path("data").path("key").asText()

        mockMvc.perform(
            get("/api/storage/meta/$key")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken)),
        ).andExpect(status().isOk)
            .andExpect(jsonPath("$.data.key").value(key))
            .andExpect(jsonPath("$.data.size").value(payload.length))

        val fullDownloadResult = mockMvc.perform(get("/api/storage/objects/$key"))
            .andExpect(request().asyncStarted())
            .andReturn()

        mockMvc.perform(asyncDispatch(fullDownloadResult))
            .andExpect(status().isOk)
            .andExpect(header().string(HttpHeaders.ACCEPT_RANGES, "bytes"))
            .andExpect(content().string(payload))

        val rangeDownloadResult = mockMvc.perform(
            get("/api/storage/objects/$key")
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
    fun shouldCompleteMultipartUploadFlow() {
        val user = authTestDataFactory.createUserWithPassword(
            username = "storage_user_2",
            nickname = "Storage User 2",
            email = "storage_user_2@example.com",
            password = TestUserFixture.DEFAULT_PASSWORD,
        )
        val accessToken = testTokenHelper.createAccessToken(user, 3600)

        val initiateResult = mockMvc.perform(
            post("/api/storage/multipart")
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .content(
                    jsonTestUtil.toJson(
                        mapOf(
                            "originalFilename" to "demo-video.mp4",
                            "contentType" to "video/mp4",
                        ),
                    ),
                ),
        ).andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(0))
            .andExpect(jsonPath("$.data.uploadId").isNotEmpty)
            .andReturn()

        val initiateJson = jsonTestUtil.readTree(initiateResult.response.contentAsString)
        val uploadId = initiateJson.path("data").path("uploadId").asText()

        val part1 = MockMultipartFile("file", "part1", MediaType.APPLICATION_OCTET_STREAM_VALUE, "abc".toByteArray())
        val part2 = MockMultipartFile("file", "part2", MediaType.APPLICATION_OCTET_STREAM_VALUE, "defg".toByteArray())

        mockMvc.perform(
            multipart("/api/storage/multipart/{uploadId}/part/{partNumber}", uploadId, 1)
                .file(part1)
                .with { request ->
                    request.method = "PUT"
                    request
                }
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken)),
        ).andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(0))

        mockMvc.perform(
            multipart("/api/storage/multipart/{uploadId}/part/{partNumber}", uploadId, 2)
                .file(part2)
                .with { request ->
                    request.method = "PUT"
                    request
                }
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken)),
        ).andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(0))

        val completeResult = mockMvc.perform(
            post("/api/storage/multipart/$uploadId/complete")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken)),
        ).andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(0))
            .andExpect(jsonPath("$.data.key").isNotEmpty)
            .andReturn()

        val completeJson = jsonTestUtil.readTree(completeResult.response.contentAsString)
        val key = completeJson.path("data").path("key").asText()

        val completeDownloadResult = mockMvc.perform(get("/api/storage/objects/$key"))
            .andExpect(request().asyncStarted())
            .andReturn()

        mockMvc.perform(asyncDispatch(completeDownloadResult))
            .andExpect(status().isOk)
            .andExpect(content().string("abcdefg"))
    }

    @Test
    fun shouldFailCompleteWhenPartChecksumCorrupted() {
        val user = authTestDataFactory.createUserWithPassword(
            username = "storage_user_3",
            nickname = "Storage User 3",
            email = "storage_user_3@example.com",
            password = TestUserFixture.DEFAULT_PASSWORD,
        )
        val accessToken = testTokenHelper.createAccessToken(user, 3600)

        val initiateResult = mockMvc.perform(
            post("/api/storage/multipart")
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .content(
                    jsonTestUtil.toJson(
                        mapOf(
                            "originalFilename" to "checksum.mp4",
                            "contentType" to "video/mp4",
                        ),
                    ),
                ),
        ).andExpect(status().isOk)
            .andReturn()

        val initiateJson = jsonTestUtil.readTree(initiateResult.response.contentAsString)
        val uploadId = initiateJson.path("data").path("uploadId").asText()

        val part1 = MockMultipartFile("file", "part1", MediaType.APPLICATION_OCTET_STREAM_VALUE, "checksum-data".toByteArray())
        mockMvc.perform(
            multipart("/api/storage/multipart/{uploadId}/part/{partNumber}", uploadId, 1)
                .file(part1)
                .with { request ->
                    request.method = "PUT"
                    request
                }
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken)),
        ).andExpect(status().isOk)

        val checksumFile = Path.of(storageTempPath, uploadId, "part-000001.sha256")
        assertThat(Files.exists(checksumFile)).isTrue()
        Files.writeString(checksumFile, "deadbeef")

        mockMvc.perform(
            post("/api/storage/multipart/$uploadId/complete")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken)),
        ).andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ErrorCode.STORAGE_MULTIPART_INCOMPLETE.code))
    }

    private fun cleanDirectory(path: Path) {
        if (!Files.exists(path)) {
            return
        }
        Files.walk(path).use { stream ->
            stream
                .sorted(Comparator.reverseOrder())
                .forEach { current ->
                    if (current != path) {
                        Files.deleteIfExists(current)
                    }
                }
        }
    }
}
