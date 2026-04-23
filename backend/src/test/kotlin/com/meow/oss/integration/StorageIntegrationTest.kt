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
