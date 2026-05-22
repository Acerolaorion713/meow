package com.meow.oss.integration

import com.meow.auth.fixture.AuthTestDataFactory
import com.meow.auth.enums.UserRole
import com.meow.common.fixture.TestUserFixture
import com.meow.common.support.JsonTestUtil
import com.meow.common.support.TestTokenHelper
import com.meow.common.util.TestSql
import com.meow.credential.CredentialTestKeys
import com.meow.credential.dto.IssueResourceCredentialRequest
import com.meow.credential.service.CredentialService
import com.meow.oss.mapper.ObjectMetaDataMapper
import com.meow.oss.security.PrivateReadUrlSigner
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.SignatureAlgorithm
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.time.Instant
import java.util.Comparator
import java.util.Date
import java.util.UUID
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.MediaType
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.context.jdbc.Sql
import org.springframework.test.context.jdbc.Sql.ExecutionPhase
import org.springframework.test.context.jdbc.SqlConfig
import org.springframework.test.web.servlet.MockMvc

@SpringBootTest(properties = [
    "meow.storage.local.multipart-part-size=5",
    "meow.storage.local.multipart-min-part-size=1",
])
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Sql(scripts = [TestSql.IDENTITY_SCHEMA, TestSql.CONTENT_SCHEMA, TestSql.RECORD_SCHEMA, TestSql.IDENTITY_CLEANUP, TestSql.CONTENT_CLEANUP, TestSql.RECORD_CLEANUP], executionPhase = ExecutionPhase.BEFORE_TEST_METHOD)
@Sql(scripts = [TestSql.RECORD_CLEANUP, TestSql.CONTENT_CLEANUP, TestSql.IDENTITY_CLEANUP], executionPhase = ExecutionPhase.AFTER_TEST_METHOD)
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
        private const val TEST_MEDIA_INTERNAL_KEY_ID = "test-media-key-1"
        private val testCredentialKeyPair = CredentialTestKeys.generateRsaKeyPair()
        private val testMediaInternalKeyPair = CredentialTestKeys.generateRsaKeyPair()
        private val testJwksFile: Path = Files.createTempFile("meow-test-credential-jwks-", ".json").also { path ->
            Files.writeString(path, CredentialTestKeys.jwksJson(TEST_CREDENTIAL_KEY_ID, testCredentialKeyPair))
            path.toFile().deleteOnExit()
        }
        private val testMediaInternalJwksFile: Path = Files.createTempFile("meow-test-media-internal-jwks-", ".json").also { path ->
            Files.writeString(path, CredentialTestKeys.jwksJson(TEST_MEDIA_INTERNAL_KEY_ID, testMediaInternalKeyPair))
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
            registry.add("meow.storage.internal-auth.jwks-url") { testMediaInternalJwksFile.toUri().toString() }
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

    @Autowired
    protected lateinit var credentialService: CredentialService

    @Autowired
    protected lateinit var privateReadUrlSigner: PrivateReadUrlSigner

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
        return createWriteToken(accessToken, bucket, key, "oss:PutObject")
    }

    protected fun createWriteToken(accessToken: String, bucket: String, key: String, action: String): String {
        return credentialService.issueResourceCredential(
            IssueResourceCredentialRequest(
                action = action,
                bucket = bucket,
                key = key,
                subject = "test-user-token",
                purpose = if (action == "oss:DeleteObject") "e2e_oss_delete" else "e2e_oss_put",
                audience = "meow-oss",
                expireSeconds = 300,
            ),
        ).token
    }

    protected fun createReadSignature(accessToken: String, bucket: String, key: String): Pair<Long, String> {
        val (sign, expires) = privateReadUrlSigner.createSignature(bucket, key, 300)
        return expires to sign
    }

    protected fun createMediaInternalToken(bucket: String, key: String, action: String): String {
        val now = Instant.now()
        val expiry = now.plusSeconds(300)
        return Jwts.builder()
            .setHeaderParam("kid", TEST_MEDIA_INTERNAL_KEY_ID)
            .setIssuer("meow-media")
            .setAudience("meow-oss-internal")
            .setSubject("media-internal-test")
            .claim("action", action)
            .claim("bucket", bucket)
            .claim("key", key)
            .setIssuedAt(Date.from(now))
            .setExpiration(Date.from(expiry))
            .signWith(testMediaInternalKeyPair.private, SignatureAlgorithm.RS256)
            .compact()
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
