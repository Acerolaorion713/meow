package com.meow.credential.service

import com.meow.common.exception.BusinessException
import com.meow.credential.CredentialTestKeys
import com.meow.credential.config.CredentialProperties
import com.meow.credential.dto.IssueResourceCredentialRequest
import com.meow.credential.key.CredentialPrivateKeyProvider
import io.jsonwebtoken.Jwts
import java.security.interfaces.RSAPublicKey
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test

class CredentialServiceTest {

    @Test
    fun `issues RS256 resource credential with kid and scoped claims`() {
        val keyPair = CredentialTestKeys.generateRsaKeyPair()
        val service = service(keyPair = keyPair, keyId = "credential-test-key", issuer = "credential-test")

        val response = service.issueResourceCredential(request(expireSeconds = 120))
        val parsed = Jwts.parserBuilder()
            .setSigningKey(keyPair.public as RSAPublicKey)
            .requireIssuer("credential-test")
            .requireAudience("meow-oss")
            .build()
            .parseClaimsJws(response.token)

        assertEquals("credential-test-key", response.kid)
        assertEquals("credential-test-key", parsed.header["kid"])
        assertEquals("RS256", parsed.header.algorithm)
        assertEquals("user:123", parsed.body.subject)
        assertTrue(parsed.body.id.isNotBlank())
        assertEquals("oss:PutObject", parsed.body["action"])
        assertEquals("public", parsed.body["bucket"])
        assertEquals("video/source.mp4", parsed.body["key"])
        assertEquals("upload_source_video", parsed.body["purpose"])
        assertTrue(parsed.body.issuedAt.time > 0)
        assertEquals(response.expiresAtEpochSecond, parsed.body.expiration.toInstant().epochSecond)
    }

    @Test
    fun `uses default expire seconds when request ttl is omitted`() {
        val keyPair = CredentialTestKeys.generateRsaKeyPair()
        val service = service(keyPair = keyPair, defaultTtl = 77)

        val before = System.currentTimeMillis() / 1000
        val response = service.issueResourceCredential(request(expireSeconds = null))
        val after = System.currentTimeMillis() / 1000

        assertTrue(response.expiresAtEpochSecond in (before + 77)..(after + 77))
    }

    @Test
    fun `clamps expire seconds to min and max`() {
        val keyPair = CredentialTestKeys.generateRsaKeyPair()
        val service = service(keyPair = keyPair, minTtl = 30, maxTtl = 60)

        val before = System.currentTimeMillis() / 1000
        val minClamped = service.issueResourceCredential(request(expireSeconds = 1))
        val maxClamped = service.issueResourceCredential(request(expireSeconds = 600))
        val after = System.currentTimeMillis() / 1000

        assertTrue(minClamped.expiresAtEpochSecond in (before + 30)..(after + 30))
        assertTrue(maxClamped.expiresAtEpochSecond in (before + 60)..(after + 60))
    }

    @Test
    fun `rejects blank required fields`() {
        val service = service(keyPair = CredentialTestKeys.generateRsaKeyPair())

        assertFailsWith<BusinessException> { service.issueResourceCredential(request(action = "")) }
        assertFailsWith<BusinessException> { service.issueResourceCredential(request(bucket = "")) }
        assertFailsWith<BusinessException> { service.issueResourceCredential(request(key = "")) }
        assertFailsWith<BusinessException> { service.issueResourceCredential(request(subject = "")) }
        assertFailsWith<BusinessException> { service.issueResourceCredential(request(purpose = "")) }
    }

    @Test
    fun `enforces action and audience allowlists`() {
        val service = service(keyPair = CredentialTestKeys.generateRsaKeyPair())

        service.issueResourceCredential(request(action = "oss:PutObject"))
        service.issueResourceCredential(request(action = "oss:DeleteObject"))
        assertFailsWith<BusinessException> { service.issueResourceCredential(request(action = "oss:GetObject")) }
        assertFailsWith<BusinessException> { service.issueResourceCredential(request(audience = "meow-media")) }
    }

    @Test
    fun `enforces purpose allowlist`() {
        val service = service(keyPair = CredentialTestKeys.generateRsaKeyPair())

        service.issueResourceCredential(request(purpose = "upload_source_video"))
        service.issueResourceCredential(request(purpose = "upload_subtitle"))
        service.issueResourceCredential(request(purpose = "upload_avatar"))
        service.issueResourceCredential(request(purpose = "upload_cover"))
        service.issueResourceCredential(request(purpose = "upload_tutorial_source"))
        service.issueResourceCredential(request(purpose = "media_output_write"))
        service.issueResourceCredential(request(purpose = "e2e_oss_put"))
        service.issueResourceCredential(request(purpose = "e2e_oss_delete"))
        assertFailsWith<BusinessException> { service.issueResourceCredential(request(purpose = "test")) }
    }

    private fun service(
        keyPair: java.security.KeyPair,
        issuer: String = "meow-credential-test",
        keyId: String = "test-key",
        defaultTtl: Long = 900,
        minTtl: Long = 30,
        maxTtl: Long = 604800,
    ): CredentialService {
        val properties = CredentialProperties(
            issuer = issuer,
            keyId = keyId,
            privateKeyPem = CredentialTestKeys.unencryptedPkcs8Pem(keyPair),
            defaultExpireSeconds = defaultTtl,
            minExpireSeconds = minTtl,
            maxExpireSeconds = maxTtl,
        )
        return CredentialServiceImpl(properties, CredentialPrivateKeyProvider(properties))
    }

    private fun request(
        action: String = "oss:PutObject",
        bucket: String = "public",
        key: String = "video/source.mp4",
        subject: String = "user:123",
        purpose: String = "upload_source_video",
        audience: String = "meow-oss",
        expireSeconds: Long? = 300,
    ): IssueResourceCredentialRequest {
        return IssueResourceCredentialRequest(
            action = action,
            bucket = bucket,
            key = key,
            subject = subject,
            purpose = purpose,
            audience = audience,
            expireSeconds = expireSeconds,
        )
    }
}
