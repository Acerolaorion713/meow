package com.meow.oss.integration

import com.meow.auth.fixture.AuthTestDataFactory
import com.meow.common.fixture.TestUserFixture
import com.meow.common.support.JsonTestUtil
import com.meow.common.support.TestTokenHelper
import com.meow.common.util.TestSql
import com.meow.oss.mapper.ObjectMetaDataMapper
import java.nio.file.Files
import java.nio.file.Path
import java.util.Comparator
import java.util.UUID
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.jdbc.Sql
import org.springframework.test.context.jdbc.Sql.ExecutionPhase
import org.springframework.test.context.jdbc.SqlConfig
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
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
abstract class StorageIntegrationTestSupport {

    @Autowired
    protected lateinit var mockMvc: MockMvc

    @Autowired
    protected lateinit var jsonTestUtil: JsonTestUtil

    @Autowired
    protected lateinit var authTestDataFactory: AuthTestDataFactory

    @Autowired
    protected lateinit var testTokenHelper: TestTokenHelper

    @Autowired
    protected lateinit var objectMetaDataMapper: ObjectMetaDataMapper

    @Value("\${meow.storage.local.base-path}")
    protected lateinit var storageBasePath: String

    @Value("\${meow.storage.local.temp-path}")
    protected lateinit var storageTempPath: String

    protected fun createAccessToken(seed: String): String {
        val suffix = UUID.randomUUID().toString().replace("-", "").take(8)
        val user = authTestDataFactory.createUserWithPassword(
            username = "${seed}_$suffix",
            nickname = "${seed}_$suffix",
            email = "${seed}_$suffix@example.com",
            password = TestUserFixture.DEFAULT_PASSWORD,
        )
        return testTokenHelper.createAccessToken(user, 3600)
    }

    protected fun createWriteToken(accessToken: String, bucket: String, key: String): String {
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

    protected fun createReadSignature(accessToken: String, bucket: String, key: String): Pair<Long, String> {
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

    protected fun cleanStorageDirectories() {
        cleanDirectory(Path.of(storageBasePath))
        cleanDirectory(Path.of(storageTempPath))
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
