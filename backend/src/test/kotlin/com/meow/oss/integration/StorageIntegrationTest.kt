package com.meow.oss.integration

import com.meow.auth.fixture.AuthTestDataFactory
import com.meow.common.exception.ErrorCode
import com.meow.common.fixture.TestUserFixture
import com.meow.common.support.JsonTestUtil
import com.meow.common.support.TestTokenHelper
import com.meow.common.util.TestSql
import com.meow.oss.mapper.ObjectMetaDataMapper
import java.nio.file.Files
import java.nio.file.Path
import java.util.Comparator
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
import org.springframework.test.context.jdbc.SqlConfig
import org.springframework.test.context.jdbc.Sql.ExecutionPhase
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
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Sql(scripts = [TestSql.SCHEMA, TestSql.CLEANUP], executionPhase = ExecutionPhase.BEFORE_TEST_METHOD)
@Sql(scripts = [TestSql.CLEANUP], executionPhase = ExecutionPhase.AFTER_TEST_METHOD)
@Sql(
    scripts = [TestSql.STORAGE_SCHEMA, TestSql.STORAGE_CLEANUP],
    executionPhase = ExecutionPhase.BEFORE_TEST_METHOD,
    config = SqlConfig(dataSource = "storageDataSource", transactionManager = "storageTransactionManager"),
)
@Sql(
    scripts = [TestSql.STORAGE_CLEANUP],
    executionPhase = ExecutionPhase.AFTER_TEST_METHOD,
    config = SqlConfig(dataSource = "storageDataSource", transactionManager = "storageTransactionManager"),
)
class StorageIntegrationTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var jsonTestUtil: JsonTestUtil

    @Autowired
    private lateinit var authTestDataFactory: AuthTestDataFactory

    @Autowired
    private lateinit var testTokenHelper: TestTokenHelper

    @Autowired
    private lateinit var objectMetaDataMapper: ObjectMetaDataMapper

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
        val key = "images/hello.txt"
        val writeToken = createWriteToken(accessToken, "public", key)

        val payload = "hello-storage"
        val uploadFile = MockMultipartFile(
            "file",
            "hello.txt",
            MediaType.TEXT_PLAIN_VALUE,
            payload.toByteArray(),
        )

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

        mockMvc.perform(
            get("/file/public/$key").param("meta", "1"),
        ).andExpect(status().isOk)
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
    fun shouldCompleteMultipartUploadFlow() {
        val user = authTestDataFactory.createUserWithPassword(
            username = "storage_user_2",
            nickname = "Storage User 2",
            email = "storage_user_2@example.com",
            password = TestUserFixture.DEFAULT_PASSWORD,
        )
        val accessToken = testTokenHelper.createAccessToken(user, 3600)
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

        val initiateJson = jsonTestUtil.readTree(initiateResult.response.contentAsString)
        val uploadId = initiateJson.path("data").path("uploadId").asText()

        val part1 = MockMultipartFile("file", "part1", MediaType.APPLICATION_OCTET_STREAM_VALUE, "abc".toByteArray())
        val part2 = MockMultipartFile("file", "part2", MediaType.APPLICATION_OCTET_STREAM_VALUE, "defg".toByteArray())

        mockMvc.perform(
            multipart("/file/public/$key")
                .file(part1)
                .with { request ->
                    request.method = "PUT"
                    request
                }
                .param("uploadId", uploadId)
                .param("partNumber", "1")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(0))

        mockMvc.perform(
            multipart("/file/public/$key")
                .file(part2)
                .with { request ->
                    request.method = "PUT"
                    request
                }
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
            .andExpect(jsonPath("$.data.key").value(key))

        val completeDownloadResult = mockMvc.perform(get("/file/public/$key"))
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

        val initiateJson = jsonTestUtil.readTree(initiateResult.response.contentAsString)
        val uploadId = initiateJson.path("data").path("uploadId").asText()

        val part1 = MockMultipartFile("file", "part1", MediaType.APPLICATION_OCTET_STREAM_VALUE, "checksum-data".toByteArray())
        mockMvc.perform(
            multipart("/file/public/$key")
                .file(part1)
                .with { request ->
                    request.method = "PUT"
                    request
                }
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
    fun shouldSupportPrivateReadBySignature() {
        val user = authTestDataFactory.createUserWithPassword(
            username = "storage_user_4",
            nickname = "Storage User 4",
            email = "storage_user_4@example.com",
            password = TestUserFixture.DEFAULT_PASSWORD,
        )
        val accessToken = testTokenHelper.createAccessToken(user, 3600)
        val key = "secret/hello.txt"
        val writeToken = createWriteToken(accessToken, "private", key)

        val uploadFile = MockMultipartFile(
            "file",
            "hello.txt",
            MediaType.TEXT_PLAIN_VALUE,
            "private-data".toByteArray(),
        )

        mockMvc.perform(
            multipart("/file/private/$key")
                .file(uploadFile)
                .with { request ->
                    request.method = "PUT"
                    request
                }
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isOk)

        mockMvc.perform(get("/file/private/$key"))
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value(ErrorCode.UNAUTHORIZED.code))

        val signResult = mockMvc.perform(
            post("/api/storage/sign/read")
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .content(
                    jsonTestUtil.toJson(
                        mapOf(
                            "bucket" to "private",
                            "key" to key,
                            "expireSeconds" to 300,
                        ),
                    ),
                ),
        ).andExpect(status().isOk)
            .andReturn()

        val signJson = jsonTestUtil.readTree(signResult.response.contentAsString)
        val expires = signJson.path("data").path("expires").asLong()
        val sign = signJson.path("data").path("sign").asText()

        val privateDownloadResult = mockMvc.perform(
            get("/file/private/$key")
                .param("expires", expires.toString())
                .param("sign", sign),
        )
            .andExpect(request().asyncStarted())
            .andReturn()

        mockMvc.perform(asyncDispatch(privateDownloadResult))
            .andExpect(status().isOk)
            .andExpect(content().string("private-data"))
    }

    @Test
    fun shouldRejectInvalidWriteTokenAndExpiredPrivateSignature() {
        val user = authTestDataFactory.createUserWithPassword(
            username = "storage_user_5",
            nickname = "Storage User 5",
            email = "storage_user_5@example.com",
            password = TestUserFixture.DEFAULT_PASSWORD,
        )
        val accessToken = testTokenHelper.createAccessToken(user, 3600)
        val key = "secure/check.txt"
        val validWriteToken = createWriteToken(accessToken, "private", key)

        val uploadFile = MockMultipartFile(
            "file",
            "check.txt",
            MediaType.TEXT_PLAIN_VALUE,
            "security-data".toByteArray(),
        )

        mockMvc.perform(
            multipart("/file/private/$key")
                .file(uploadFile)
                .with { request ->
                    request.method = "PUT"
                    request
                }
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", "bad.token"),
        ).andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value(ErrorCode.TOKEN_INVALID.code))

        mockMvc.perform(
            multipart("/file/private/$key")
                .file(uploadFile)
                .with { request ->
                    request.method = "PUT"
                    request
                }
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", validWriteToken),
        ).andExpect(status().isOk)

        val signResult = mockMvc.perform(
            post("/api/storage/sign/read")
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .content(
                    jsonTestUtil.toJson(
                        mapOf(
                            "bucket" to "private",
                            "key" to key,
                            "expireSeconds" to 30,
                        ),
                    ),
                ),
        ).andExpect(status().isOk)
            .andReturn()

        val signJson = jsonTestUtil.readTree(signResult.response.contentAsString)
        val sign = signJson.path("data").path("sign").asText()

        mockMvc.perform(
            get("/file/private/$key")
                .param("expires", "1")
                .param("sign", sign),
        ).andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value(ErrorCode.TOKEN_EXPIRED.code))
    }

    @Test
    fun shouldDeduplicatePhysicalFileForSameContent() {
        val user = authTestDataFactory.createUserWithPassword(
            username = "storage_user_6",
            nickname = "Storage User 6",
            email = "storage_user_6@example.com",
            password = TestUserFixture.DEFAULT_PASSWORD,
        )
        val accessToken = testTokenHelper.createAccessToken(user, 3600)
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
                .with { request ->
                    request.method = "PUT"
                    request
                }
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken1),
        ).andExpect(status().isOk)

        mockMvc.perform(
            multipart("/file/public/$key2")
                .file(file2)
                .with { request ->
                    request.method = "PUT"
                    request
                }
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
        val user = authTestDataFactory.createUserWithPassword(
            username = "storage_user_7",
            nickname = "Storage User 7",
            email = "storage_user_7@example.com",
            password = TestUserFixture.DEFAULT_PASSWORD,
        )
        val accessToken = testTokenHelper.createAccessToken(user, 3600)
        val key1 = "docs/ref-a.txt"
        val key2 = "docs/ref-b.txt"
        val writeToken1 = createWriteToken(accessToken, "public", key1)
        val writeToken2 = createWriteToken(accessToken, "public", key2)
        val content = "shared-reference-content"

        val file1 = MockMultipartFile("file", "ref-a.txt", MediaType.TEXT_PLAIN_VALUE, content.toByteArray())
        val file2 = MockMultipartFile("file", "ref-b.txt", MediaType.TEXT_PLAIN_VALUE, content.toByteArray())

        mockMvc.perform(
            multipart("/file/public/$key1")
                .file(file1)
                .with { request ->
                    request.method = "PUT"
                    request
                }
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken1),
        ).andExpect(status().isOk)

        mockMvc.perform(
            multipart("/file/public/$key2")
                .file(file2)
                .with { request ->
                    request.method = "PUT"
                    request
                }
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken2),
        ).andExpect(status().isOk)

        val sharedMeta = objectMetaDataMapper.findByBucketAndKey("public", key1)
        assertThat(sharedMeta).isNotNull
        val sharedPath = Path.of(sharedMeta!!.physicalPath)
        assertThat(Files.exists(sharedPath)).isTrue()

        mockMvc.perform(
            delete("/file/public/$key1")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken1),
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
                .header("X-Write-Token", writeToken2),
        ).andExpect(status().isOk)

        assertThat(Files.exists(sharedPath)).isFalse()
    }

    @Test
    fun shouldSupportOpenEndedAndSuffixRangeRequests() {
        val user = authTestDataFactory.createUserWithPassword(
            username = "storage_user_8",
            nickname = "Storage User 8",
            email = "storage_user_8@example.com",
            password = TestUserFixture.DEFAULT_PASSWORD,
        )
        val accessToken = testTokenHelper.createAccessToken(user, 3600)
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
        val user = authTestDataFactory.createUserWithPassword(
            username = "storage_user_9",
            nickname = "Storage User 9",
            email = "storage_user_9@example.com",
            password = TestUserFixture.DEFAULT_PASSWORD,
        )
        val accessToken = testTokenHelper.createAccessToken(user, 3600)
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

        mockMvc.perform(
            get("/file/public/$key")
                .header(HttpHeaders.RANGE, "bytes=100-50"),
        ).andExpect(status().isRequestedRangeNotSatisfiable)
            .andExpect(header().string(HttpHeaders.ACCEPT_RANGES, "bytes"))

        mockMvc.perform(
            get("/file/public/$key")
                .header(HttpHeaders.RANGE, "bytes=999-1000"),
        ).andExpect(status().isRequestedRangeNotSatisfiable)
            .andExpect(header().string(HttpHeaders.ACCEPT_RANGES, "bytes"))

        mockMvc.perform(
            get("/file/public/$key")
                .header(HttpHeaders.RANGE, "bytes=abc"),
        ).andExpect(status().isRequestedRangeNotSatisfiable)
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

        // 当前实现采用 parseRanges(range).firstOrNull()，即多 Range 退化为首个区间。
        mockMvc.perform(asyncDispatch(multiRangeResult))
            .andExpect(status().isPartialContent)
            .andExpect(header().string(HttpHeaders.CONTENT_RANGE, "bytes 0-1/13"))
            .andExpect(content().string("he"))
    }

    @Test
    fun shouldHandleZeroByteObjectUploadDownloadAndDedupe() {
        val user = authTestDataFactory.createUserWithPassword(
            username = "storage_user_10",
            nickname = "Storage User 10",
            email = "storage_user_10@example.com",
            password = TestUserFixture.DEFAULT_PASSWORD,
        )
        val accessToken = testTokenHelper.createAccessToken(user, 3600)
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
        assertThat(meta1).isNotNull
        assertThat(meta2).isNotNull
        assertThat(meta1!!.fileHash).isEqualTo(meta2!!.fileHash)
        assertThat(meta1.physicalPath).isEqualTo(meta2.physicalPath)
    }

    @Test
    fun shouldReturnNotFoundWhenObjectDoesNotExist() {
        val user = authTestDataFactory.createUserWithPassword(
            username = "storage_user_11",
            nickname = "Storage User 11",
            email = "storage_user_11@example.com",
            password = TestUserFixture.DEFAULT_PASSWORD,
        )
        val accessToken = testTokenHelper.createAccessToken(user, 3600)
        val missingPublicKey = "missing/not-found.txt"

        mockMvc.perform(get("/file/public/$missingPublicKey"))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value(ErrorCode.STORAGE_OBJECT_NOT_FOUND.code))

        mockMvc.perform(get("/file/public/$missingPublicKey").param("meta", "1"))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value(ErrorCode.STORAGE_OBJECT_NOT_FOUND.code))

        val writeToken = createWriteToken(accessToken, "public", missingPublicKey)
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

    @Test
    fun shouldRejectWriteTokenWhenBucketOrKeyDoesNotMatch() {
        val user = authTestDataFactory.createUserWithPassword(
            username = "storage_user_12",
            nickname = "Storage User 12",
            email = "storage_user_12@example.com",
            password = TestUserFixture.DEFAULT_PASSWORD,
        )
        val accessToken = testTokenHelper.createAccessToken(user, 3600)

        val keyA = "token/a.txt"
        val keyB = "token/b.txt"
        val tokenForA = createWriteToken(accessToken, "public", keyA)
        val tokenForB = createWriteToken(accessToken, "public", keyB)
        val uploadFile = MockMultipartFile("file", "a.txt", MediaType.TEXT_PLAIN_VALUE, "token-check".toByteArray())

        mockMvc.perform(
            multipart("/file/public/$keyB")
                .file(uploadFile)
                .with { request ->
                    request.method = "PUT"
                    request
                }
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", tokenForA),
        ).andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value(ErrorCode.TOKEN_INVALID.code))

        mockMvc.perform(
            multipart("/file/private/$keyA")
                .file(uploadFile)
                .with { request ->
                    request.method = "PUT"
                    request
                }
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", tokenForA),
        ).andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value(ErrorCode.TOKEN_INVALID.code))

        val initiateResult = mockMvc.perform(
            post("/file/public/$keyA")
                .param("uploads", "1")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", tokenForA),
        ).andExpect(status().isOk)
            .andReturn()
        val uploadId = jsonTestUtil.readTree(initiateResult.response.contentAsString).path("data").path("uploadId").asText()

        val partFile = MockMultipartFile("file", "part", MediaType.APPLICATION_OCTET_STREAM_VALUE, "part-data".toByteArray())
        mockMvc.perform(
            multipart("/file/public/$keyB")
                .file(partFile)
                .with { request ->
                    request.method = "PUT"
                    request
                }
                .param("uploadId", uploadId)
                .param("partNumber", "1")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", tokenForB),
        ).andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value(ErrorCode.STORAGE_UPLOAD_NOT_FOUND.code))

        val userB = authTestDataFactory.createUserWithPassword(
            username = "storage_user_12_b",
            nickname = "Storage User 12 B",
            email = "storage_user_12_b@example.com",
            password = TestUserFixture.DEFAULT_PASSWORD,
        )
        val accessTokenB = testTokenHelper.createAccessToken(userB, 3600)
        mockMvc.perform(
            multipart("/file/public/$keyA")
                .file(uploadFile)
                .with { request ->
                    request.method = "PUT"
                    request
                }
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessTokenB))
                .header("X-Write-Token", tokenForA),
        ).andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(0))

        val keyPrivate = "token/private-a.txt"
        val privateToken = createWriteToken(accessToken, "private", keyPrivate)
        val initPrivateResult = mockMvc.perform(
            post("/file/private/$keyPrivate")
                .param("uploads", "1")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", privateToken),
        ).andExpect(status().isOk)
            .andReturn()
        val privateUploadId = jsonTestUtil.readTree(initPrivateResult.response.contentAsString).path("data").path("uploadId").asText()

        mockMvc.perform(
            multipart("/file/public/$keyPrivate")
                .file(partFile)
                .with { request ->
                    request.method = "PUT"
                    request
                }
                .param("uploadId", privateUploadId)
                .param("partNumber", "1")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", createWriteToken(accessToken, "public", keyPrivate)),
        ).andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value(ErrorCode.STORAGE_UPLOAD_NOT_FOUND.code))
    }

    @Test
    fun shouldRejectReadSignatureWhenKeyOrExpiresTampered() {
        val user = authTestDataFactory.createUserWithPassword(
            username = "storage_user_13",
            nickname = "Storage User 13",
            email = "storage_user_13@example.com",
            password = TestUserFixture.DEFAULT_PASSWORD,
        )
        val accessToken = testTokenHelper.createAccessToken(user, 3600)
        val key = "signed/tamper.txt"
        val writeToken = createWriteToken(accessToken, "private", key)

        val uploadFile = MockMultipartFile("file", "tamper.txt", MediaType.TEXT_PLAIN_VALUE, "tamper-test".toByteArray())
        mockMvc.perform(
            multipart("/file/private/$key")
                .file(uploadFile)
                .with { request ->
                    request.method = "PUT"
                    request
                }
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isOk)

        val (expires, sign) = createReadSignature(accessToken, "private", key)

        mockMvc.perform(
            get("/file/private/signed/tamper-other.txt")
                .param("expires", expires.toString())
                .param("sign", sign),
        ).andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value(ErrorCode.TOKEN_INVALID.code))

        mockMvc.perform(
            get("/file/private/$key")
                .param("expires", (expires + 60).toString())
                .param("sign", sign),
        ).andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value(ErrorCode.TOKEN_INVALID.code))

        mockMvc.perform(get("/file/private/$key").param("expires", expires.toString()))
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value(ErrorCode.UNAUTHORIZED.code))

        mockMvc.perform(get("/file/private/$key").param("sign", sign))
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value(ErrorCode.UNAUTHORIZED.code))

        mockMvc.perform(
            get("/file/public/$key")
                .param("expires", expires.toString())
                .param("sign", sign),
        ).andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value(ErrorCode.STORAGE_OBJECT_NOT_FOUND.code))

        mockMvc.perform(
            get("/file/private/$key")
                .param("expires", expires.toString())
                .param("sign", "bad-sign-format"),
        ).andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value(ErrorCode.TOKEN_INVALID.code))
    }

    @Test
    fun shouldFailCompleteWhenMultipartPartMissing() {
        val user = authTestDataFactory.createUserWithPassword(
            username = "storage_user_14",
            nickname = "Storage User 14",
            email = "storage_user_14@example.com",
            password = TestUserFixture.DEFAULT_PASSWORD,
        )
        val accessToken = testTokenHelper.createAccessToken(user, 3600)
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
                .with { request ->
                    request.method = "PUT"
                    request
                }
                .param("uploadId", uploadId)
                .param("partNumber", "1")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isOk)

        mockMvc.perform(
            multipart("/file/public/$key")
                .file(part3)
                .with { request ->
                    request.method = "PUT"
                    request
                }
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
    fun shouldReplaceExistingObjectWhenUploadingSameKeyAgain() {
        val user = authTestDataFactory.createUserWithPassword(
            username = "storage_user_15",
            nickname = "Storage User 15",
            email = "storage_user_15@example.com",
            password = TestUserFixture.DEFAULT_PASSWORD,
        )
        val accessToken = testTokenHelper.createAccessToken(user, 3600)
        val key = "docs/replace.txt"
        val writeToken = createWriteToken(accessToken, "public", key)

        val fileV1 = MockMultipartFile("file", "replace.txt", MediaType.TEXT_PLAIN_VALUE, "first-content".toByteArray())
        val fileV2 = MockMultipartFile("file", "replace.txt", MediaType.TEXT_PLAIN_VALUE, "second-content-updated".toByteArray())

        mockMvc.perform(
            multipart("/file/public/$key")
                .file(fileV1)
                .with { request ->
                    request.method = "PUT"
                    request
                }
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isOk)

        val oldMeta = objectMetaDataMapper.findByBucketAndKey("public", key)
        assertThat(oldMeta).isNotNull
        val oldPath = Path.of(oldMeta!!.physicalPath)
        val oldHash = oldMeta.fileHash
        assertThat(Files.exists(oldPath)).isTrue()

        mockMvc.perform(
            multipart("/file/public/$key")
                .file(fileV2)
                .with { request ->
                    request.method = "PUT"
                    request
                }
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
    fun shouldRejectInvalidObjectKeyOrPathTraversalKey() {
        val user = authTestDataFactory.createUserWithPassword(
            username = "storage_user_16",
            nickname = "Storage User 16",
            email = "storage_user_16@example.com",
            password = TestUserFixture.DEFAULT_PASSWORD,
        )
        val accessToken = testTokenHelper.createAccessToken(user, 3600)

        mockMvc.perform(
            post("/api/storage/token/write")
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .content(jsonTestUtil.toJson(mapOf("bucket" to "public", "key" to "../evil.txt", "expireSeconds" to 300))),
        ).andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ErrorCode.BAD_REQUEST.code))

        mockMvc.perform(
            post("/api/storage/token/write")
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .content(jsonTestUtil.toJson(mapOf("bucket" to "public", "key" to "a/../../b.txt", "expireSeconds" to 300))),
        ).andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ErrorCode.BAD_REQUEST.code))

        mockMvc.perform(
            post("/api/storage/token/write")
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .content(jsonTestUtil.toJson(mapOf("bucket" to "public", "key" to "a//b.txt", "expireSeconds" to 300))),
        ).andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ErrorCode.BAD_REQUEST.code))

        mockMvc.perform(
            post("/api/storage/token/write")
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .content(jsonTestUtil.toJson(mapOf("bucket" to "public", "key" to "%2e%2e/evil.txt", "expireSeconds" to 300))),
        ).andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ErrorCode.BAD_REQUEST.code))

        val chineseKey = "docs/中文 空格 1.txt"
        val chineseToken = createWriteToken(accessToken, "public", chineseKey)
        val specialFile = MockMultipartFile("file", "中文.txt", MediaType.TEXT_PLAIN_VALUE, "special-key".toByteArray())
        mockMvc.perform(
            multipart("/file/public/$chineseKey")
                .file(specialFile)
                .with { request ->
                    request.method = "PUT"
                    request
                }
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .header("X-Write-Token", chineseToken),
        ).andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(0))
    }

    @Test
    fun shouldRejectInvalidPartNumberAndSupportDuplicatePartOverwrite() {
        val user = authTestDataFactory.createUserWithPassword(
            username = "storage_user_17",
            nickname = "Storage User 17",
            email = "storage_user_17@example.com",
            password = TestUserFixture.DEFAULT_PASSWORD,
        )
        val accessToken = testTokenHelper.createAccessToken(user, 3600)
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
        val user = authTestDataFactory.createUserWithPassword(
            username = "storage_user_18",
            nickname = "Storage User 18",
            email = "storage_user_18@example.com",
            password = TestUserFixture.DEFAULT_PASSWORD,
        )
        val accessToken = testTokenHelper.createAccessToken(user, 3600)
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
    fun shouldRetainOldPhysicalFileWhenOverwritingSharedKeyReference() {
        val user = authTestDataFactory.createUserWithPassword(
            username = "storage_user_19",
            nickname = "Storage User 19",
            email = "storage_user_19@example.com",
            password = TestUserFixture.DEFAULT_PASSWORD,
        )
        val accessToken = testTokenHelper.createAccessToken(user, 3600)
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

        // keyB 仍引用旧内容，旧物理文件不应被删除。
        assertThat(Files.exists(sharedPath)).isTrue()

        val downloadB = mockMvc.perform(get("/file/public/$keyB"))
            .andExpect(request().asyncStarted())
            .andReturn()
        mockMvc.perform(asyncDispatch(downloadB))
            .andExpect(status().isOk)
            .andExpect(content().string("same-content"))
    }

    @Test
    fun shouldHandleContentTypeMetadataFromRawAndMultipartRequests() {
        val user = authTestDataFactory.createUserWithPassword(
            username = "storage_user_20",
            nickname = "Storage User 20",
            email = "storage_user_20@example.com",
            password = TestUserFixture.DEFAULT_PASSWORD,
        )
        val accessToken = testTokenHelper.createAccessToken(user, 3600)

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

    private fun createWriteToken(accessToken: String, bucket: String, key: String): String {
        val result = mockMvc.perform(
            post("/api/storage/token/write")
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .content(
                    jsonTestUtil.toJson(
                        mapOf(
                            "bucket" to bucket,
                            "key" to key,
                            "expireSeconds" to 300,
                        ),
                    ),
                ),
        ).andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(0))
            .andReturn()

        val json = jsonTestUtil.readTree(result.response.contentAsString)
        return json.path("data").path("token").asText()
    }

    private fun createReadSignature(accessToken: String, bucket: String, key: String): Pair<Long, String> {
        val result = mockMvc.perform(
            post("/api/storage/sign/read")
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                .content(
                    jsonTestUtil.toJson(
                        mapOf(
                            "bucket" to bucket,
                            "key" to key,
                            "expireSeconds" to 300,
                        ),
                    ),
                ),
        ).andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(0))
            .andReturn()

        val json = jsonTestUtil.readTree(result.response.contentAsString)
        val expires = json.path("data").path("expires").asLong()
        val sign = json.path("data").path("sign").asText()
        return expires to sign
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
