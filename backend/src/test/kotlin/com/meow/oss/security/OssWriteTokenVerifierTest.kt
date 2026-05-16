package com.meow.oss.security

import com.fasterxml.jackson.databind.ObjectMapper
import com.meow.common.exception.BusinessException
import com.meow.credential.CredentialTestKeys
import com.meow.credential.config.CredentialProperties
import com.meow.credential.dto.IssueResourceCredentialRequest
import com.meow.credential.key.CredentialPrivateKeyProvider
import com.meow.credential.service.CredentialServiceImpl
import com.meow.oss.config.StorageAuthProperties
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.SignatureAlgorithm
import java.nio.file.Path
import java.time.Instant
import java.util.Date
import kotlin.test.assertFailsWith
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class OssWriteTokenVerifierTest {

    @TempDir
    lateinit var tempDir: Path

    @Test
    fun `accepts credential signed PutObject token`() {
        val fixture = fixture()
        val token = fixture.issue(bucket = "public", key = "a/b.txt")

        fixture.verifier.verifyToken("public", "a/b.txt", token, "oss:PutObject")
    }

    @Test
    fun `rejects mismatched bucket key and action`() {
        val fixture = fixture()
        val token = fixture.issue(bucket = "public", key = "a/b.txt")
        val deleteToken = fixture.issue(bucket = "public", key = "a/b.txt", action = "oss:DeleteObject")

        fixture.verifier.verifyToken("public", "a/b.txt", deleteToken, "oss:DeleteObject")
        assertFailsWith<BusinessException> { fixture.verifier.verifyToken("private", "a/b.txt", token, "oss:PutObject") }
        assertFailsWith<BusinessException> { fixture.verifier.verifyToken("public", "a/c.txt", token, "oss:PutObject") }
        assertFailsWith<BusinessException> { fixture.verifier.verifyToken("public", "a/b.txt", deleteToken, "oss:PutObject") }
        assertFailsWith<BusinessException> { fixture.verifier.verifyToken("public", "a/b.txt", token, "oss:DeleteObject") }
    }

    @Test
    fun `rejects token with wrong audience`() {
        val fixture = fixture()
        val token = fixture.issue(bucket = "public", key = "a/b.txt", audience = "meow-media", direct = true)

        assertFailsWith<BusinessException> { fixture.verifier.verifyToken("public", "a/b.txt", token, "oss:PutObject") }
    }

    @Test
    fun `rejects expired token unknown kid and invalid signature`() {
        val fixture = fixture()
        val expired = fixture.issue(bucket = "public", key = "expired.txt", expireSeconds = -60, direct = true)
        val unknownKid = fixture.issue(bucket = "public", key = "kid.txt", kid = "missing-kid", direct = true)
        val otherKey = CredentialTestKeys.generateRsaKeyPair()
        val invalidSignature = fixture.issue(bucket = "public", key = "sig.txt", signingKey = otherKey, direct = true)

        assertFailsWith<BusinessException> { fixture.verifier.verifyToken("public", "expired.txt", expired, "oss:PutObject") }
        assertFailsWith<BusinessException> { fixture.verifier.verifyToken("public", "kid.txt", unknownKid, "oss:PutObject") }
        assertFailsWith<BusinessException> { fixture.verifier.verifyToken("public", "sig.txt", invalidSignature, "oss:PutObject") }
    }

    @Test
    fun `force refresh accepts token signed by newly published jwks key`() {
        val oldKey = CredentialTestKeys.generateRsaKeyPair()
        val newKey = CredentialTestKeys.generateRsaKeyPair()
        val jwksFile = tempDir.resolve("credential-jwks.json")
        jwksFile.toFile().writeText(CredentialTestKeys.jwksJson("old", oldKey), Charsets.UTF_8)
        val verifier = verifier(jwksFile)
        val oldToken = directToken(oldKey, "old", "public", "old.txt")
        verifier.verifyToken("public", "old.txt", oldToken, "oss:PutObject")

        jwksFile.toFile().writeText(CredentialTestKeys.jwksJson("new", newKey), Charsets.UTF_8)
        val newToken = directToken(newKey, "new", "public", "new.txt")

        verifier.verifyToken("public", "new.txt", newToken, "oss:PutObject")
    }

    private fun fixture(): Fixture {
        val keyPair = CredentialTestKeys.generateRsaKeyPair()
        val jwksFile = tempDir.resolve("credential-jwks.json")
        jwksFile.toFile().writeText(CredentialTestKeys.jwksJson("test-key", keyPair), Charsets.UTF_8)
        val properties = CredentialProperties(
            issuer = "meow-credential-test",
            keyId = "test-key",
            privateKeyPem = CredentialTestKeys.unencryptedPkcs8Pem(keyPair),
            minExpireSeconds = 30,
        )
        val service = CredentialServiceImpl(properties, CredentialPrivateKeyProvider(properties))
        return Fixture(service, verifier(jwksFile), keyPair)
    }

    private fun verifier(jwksFile: Path): OssWriteTokenVerifier {
        val authProperties = StorageAuthProperties(
            issuer = "meow-credential-test",
            audience = "meow-oss",
            jwksUrl = jwksFile.toString(),
            jwksCacheSeconds = 3600,
        )
        val objectMapper = ObjectMapper()
        return OssWriteTokenVerifier(
            authProperties,
            JwksKeyProvider(authProperties, objectMapper),
            objectMapper,
        )
    }

    private fun directToken(
        keyPair: java.security.KeyPair,
        kid: String,
        bucket: String,
        key: String,
        action: String = "oss:PutObject",
        expireSeconds: Long = 300,
        audience: String = "meow-oss",
    ): String {
        val now = Instant.now()
        return Jwts.builder()
            .setIssuer("meow-credential-test")
            .setSubject("user:123")
            .setAudience(audience)
            .claim("action", action)
            .claim("bucket", bucket)
            .claim("key", key)
            .claim("purpose", "e2e_oss_put")
            .setIssuedAt(Date.from(now))
            .setExpiration(Date.from(now.plusSeconds(expireSeconds)))
            .setHeaderParam("kid", kid)
            .signWith(keyPair.private, SignatureAlgorithm.RS256)
            .compact()
    }

    private inner class Fixture(
        val service: CredentialServiceImpl,
        val verifier: OssWriteTokenVerifier,
        val keyPair: java.security.KeyPair,
    ) {
        fun issue(
            bucket: String,
            key: String,
            action: String = "oss:PutObject",
            expireSeconds: Long = 300,
            audience: String = "meow-oss",
            kid: String = "test-key",
            signingKey: java.security.KeyPair = keyPair,
            direct: Boolean = false,
        ): String {
            if (direct) {
                return directToken(signingKey, kid, bucket, key, action, expireSeconds, audience)
            }
            return service.issueResourceCredential(
                IssueResourceCredentialRequest(
                    action = action,
                    bucket = bucket,
                    key = key,
                    subject = "user:123",
                    purpose = "e2e_oss_put",
                    audience = audience,
                    expireSeconds = expireSeconds,
                )
            ).token
        }
    }
}
