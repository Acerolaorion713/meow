package com.meow.oss.integration

import com.meow.auth.fixture.AuthTestDataFactory
import com.meow.auth.enums.UserRole
import com.meow.common.fixture.TestUserFixture
import com.meow.common.support.JsonTestUtil
import com.meow.common.support.TestTokenHelper
import com.meow.common.util.TestSql
import com.meow.credential.CredentialTestKeys
import com.meow.oss.mapper.ObjectMetaDataMapper
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.Comparator
import java.util.UUID
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.context.jdbc.Sql
import org.springframework.test.context.jdbc.Sql.ExecutionPhase
import org.springframework.test.context.jdbc.SqlConfig
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@SpringBootTest(properties = [
    "meow.storage.local.multipart-part-size=5",
    "meow.storage.local.multipart-min-part-size=1",
])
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

    companion object {
        private const val TEST_CREDENTIAL_KEY_ID = "test-key-1"
        private val testCredentialKeyPair = CredentialTestKeys.generateRsaKeyPair()
        private val testJwksFile: Path = Files.createTempFile("meow-test-credential-jwks-", ".json").also { path ->
            Files.writeString(path, CredentialTestKeys.jwksJson(TEST_CREDENTIAL_KEY_ID, testCredentialKeyPair))
            path.toFile().deleteOnExit()
        }

        @JvmStatic
        @DynamicPropertySource
        fun credentialProperties(registry: DynamicPropertyRegistry) {
            registry.add("meow.credential.key-id") { TEST_CREDENTIAL_KEY_ID }
            registry.add("meow.credential.private-key-pem") {
                CredentialTestKeys.unencryptedPkcs8Pem(testCredentialKeyPair)
            }
            registry.add("meow.storage.auth.jwks-url") { testJwksFile.toUri().toString() }
        }
    }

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

    protected fun createAccessToken(seed: String, role: UserRole = UserRole.USER): String {
        val suffix = UUID.randomUUID().toString().replace("-", "").take(8)
        val user = authTestDataFactory.createUserWithPassword(
            username = "${seed}_$suffix",
            nickname = "${seed}_$suffix",
            email = "${seed}_$suffix@example.com",
            password = TestUserFixture.DEFAULT_PASSWORD,
        )
        user.role = role.name
        return testTokenHelper.createAccessToken(user, 3600)
    }

    protected fun createWriteToken(accessToken: String, bucket: String, key: String): String {
        val result = mockMvc.perform(
            post("/file/$bucket/$key")
                .param("tokenWrite", "1")
                .param("expireSeconds", "300")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
        ).andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(0))
            .andReturn()

        val json = jsonTestUtil.readTree(result.response.contentAsString)
        return json.path("data").path("token").asText()
    }

    protected fun createReadSignature(accessToken: String, bucket: String, key: String): Pair<Long, String> {
        val result = mockMvc.perform(
            post("/file/$bucket/$key")
                .param("signRead", "1")
                .param("expireSeconds", "300")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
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

    protected fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        return digest.digest(bytes).joinToString("") { "%02x".format(it) }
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
