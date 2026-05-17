package com.meow.oss.security

import com.fasterxml.jackson.databind.ObjectMapper
import com.meow.oss.config.StorageAuthProperties
import java.math.BigInteger
import java.nio.file.Path
import java.security.KeyPairGenerator
import java.security.interfaces.RSAPublicKey
import java.util.Base64
import kotlin.test.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class JwksKeyProviderTest {

    @TempDir
    lateinit var tempDir: Path

    @Test
    fun `force refresh reloads jwks even when ttl has not expired`() {
        val oldKey = rsaPublicKey()
        val newKey = rsaPublicKey()
        val jwksFile = tempDir.resolve("oss-jwks.json")
        jwksFile.toFile().writeText(jwksJson("old", oldKey), Charsets.UTF_8)

        val provider = JwksKeyProvider(
            StorageAuthProperties(
                issuer = "meow-test",
                jwksUrl = jwksFile.toString(),
                jwksCacheSeconds = 3600,
            ),
            ObjectMapper(),
        )

        assertEquals(oldKey.modulus, provider.getKey("old").modulus)

        jwksFile.toFile().writeText(jwksJson("new", newKey), Charsets.UTF_8)

        val refreshed = provider.getKey("new", forceRefresh = true)
        assertEquals(newKey.modulus, refreshed.modulus)
        assertEquals(newKey.publicExponent, refreshed.publicExponent)
    }

    @Test
    fun `clamps low jwks cache ttl to avoid immediate expiration`() {
        val oldKey = rsaPublicKey()
        val newKey = rsaPublicKey()
        val jwksFile = tempDir.resolve("oss-jwks-low-ttl.json")
        jwksFile.toFile().writeText(jwksJson("old", oldKey), Charsets.UTF_8)

        val provider = JwksKeyProvider(
            StorageAuthProperties(
                issuer = "meow-test",
                jwksUrl = jwksFile.toString(),
                jwksCacheSeconds = 0,
            ),
            ObjectMapper(),
        )

        assertEquals(oldKey.modulus, provider.getKey("old").modulus)

        jwksFile.toFile().writeText(jwksJson("new", newKey), Charsets.UTF_8)

        val cached = provider.getKey("old")
        assertEquals(oldKey.modulus, cached.modulus)
        assertEquals(oldKey.publicExponent, cached.publicExponent)
    }

    private fun rsaPublicKey(): RSAPublicKey {
        val generator = KeyPairGenerator.getInstance("RSA")
        generator.initialize(2048)
        return generator.generateKeyPair().public as RSAPublicKey
    }

    private fun jwksJson(kid: String, key: RSAPublicKey): String {
        return """
            {
              "keys": [
                {
                  "kty": "RSA",
                  "kid": "$kid",
                  "alg": "RS256",
                  "use": "sig",
                  "n": "${base64UrlUnsigned(key.modulus)}",
                  "e": "${base64UrlUnsigned(key.publicExponent)}"
                }
              ]
            }
        """.trimIndent()
    }

    private fun base64UrlUnsigned(value: BigInteger): String {
        val bytes = value.toByteArray().dropWhile { it == 0.toByte() }.toByteArray()
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }
}
