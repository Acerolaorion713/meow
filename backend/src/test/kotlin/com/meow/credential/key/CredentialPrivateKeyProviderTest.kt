package com.meow.credential.key

import com.meow.credential.CredentialTestKeys
import com.meow.credential.config.CredentialProperties
import java.nio.file.Path
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class CredentialPrivateKeyProviderTest {

    @TempDir
    lateinit var tempDir: Path

    @Test
    fun `loads unencrypted PKCS8 private key from pem string`() {
        val keyPair = CredentialTestKeys.generateRsaKeyPair()
        val provider = CredentialPrivateKeyProvider(
            CredentialProperties(privateKeyPem = CredentialTestKeys.unencryptedPkcs8Pem(keyPair))
        )

        assertEquals("RSA", provider.getPrivateKey().algorithm)
    }

    @Test
    fun `loads encrypted PKCS8 private key with correct passphrase`() {
        val keyPair = CredentialTestKeys.generateRsaKeyPair()
        val provider = CredentialPrivateKeyProvider(
            CredentialProperties(
                privateKeyPem = CredentialTestKeys.encryptedPkcs8Pem(keyPair, "correct-passphrase"),
                privateKeyPassphrase = "correct-passphrase",
            )
        )

        assertEquals("RSA", provider.getPrivateKey().algorithm)
    }

    @Test
    fun `encrypted PKCS8 private key fails with wrong passphrase`() {
        val keyPair = CredentialTestKeys.generateRsaKeyPair()
        val provider = CredentialPrivateKeyProvider(
            CredentialProperties(
                privateKeyPem = CredentialTestKeys.encryptedPkcs8Pem(keyPair, "correct-passphrase"),
                privateKeyPassphrase = "wrong-passphrase",
            )
        )

        val error = assertFailsWith<IllegalArgumentException> {
            provider.getPrivateKey()
        }
        assertEquals("Unable to decrypt credential private key with configured passphrase", error.message)
    }

    @Test
    fun `loads private key from file uri`() {
        val keyPair = CredentialTestKeys.generateRsaKeyPair()
        val pemFile = tempDir.resolve("credential-private.pem")
        pemFile.toFile().writeText(CredentialTestKeys.unencryptedPkcs8Pem(keyPair), Charsets.UTF_8)
        val provider = CredentialPrivateKeyProvider(
            CredentialProperties(privateKeyPem = pemFile.toUri().toString())
        )

        assertEquals("RSA", provider.getPrivateKey().algorithm)
    }

    @Test
    fun `loads private key from plain file path`() {
        val keyPair = CredentialTestKeys.generateRsaKeyPair()
        val pemFile = tempDir.resolve("credential-private-plain-path.pem")
        pemFile.toFile().writeText(CredentialTestKeys.unencryptedPkcs8Pem(keyPair), Charsets.UTF_8)
        val provider = CredentialPrivateKeyProvider(
            CredentialProperties(privateKeyPem = pemFile.toString())
        )

        assertEquals("RSA", provider.getPrivateKey().algorithm)
    }

    @Test
    fun `missing private key fails clearly when used`() {
        val provider = CredentialPrivateKeyProvider(CredentialProperties(privateKeyPem = ""))

        val error = assertFailsWith<IllegalStateException> {
            provider.getPrivateKey()
        }
        assertEquals("Credential private key is missing", error.message)
    }

    @Test
    fun `errors do not include pem content or passphrase`() {
        val secret = "do-not-leak-passphrase"
        val badPem = "-----BEGIN ENCRYPTED PRIVATE KEY-----\nnot-base64\n-----END ENCRYPTED PRIVATE KEY-----"
        val provider = CredentialPrivateKeyProvider(
            CredentialProperties(privateKeyPem = badPem, privateKeyPassphrase = secret)
        )

        val error = assertFailsWith<IllegalArgumentException> {
            provider.getPrivateKey()
        }
        val text = "${error.message} ${error.cause?.message.orEmpty()}"
        kotlin.test.assertFalse(text.contains(secret))
        kotlin.test.assertFalse(text.contains("not-base64"))
    }
}
