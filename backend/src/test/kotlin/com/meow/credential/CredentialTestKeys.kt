package com.meow.credential

import java.math.BigInteger
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.interfaces.RSAPublicKey
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.EncryptedPrivateKeyInfo
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object CredentialTestKeys {
    fun generateRsaKeyPair(): KeyPair {
        val generator = KeyPairGenerator.getInstance("RSA")
        generator.initialize(2048)
        return generator.generateKeyPair()
    }

    fun unencryptedPkcs8Pem(keyPair: KeyPair): String {
        return pem("PRIVATE KEY", keyPair.private.encoded)
    }

    fun encryptedPkcs8Pem(keyPair: KeyPair, passphrase: String): String {
        val algorithm = "PBEWithSHA1AndDESede"
        val secretKeyFactory = SecretKeyFactory.getInstance(algorithm)
        val secretKey = secretKeyFactory.generateSecret(PBEKeySpec(passphrase.toCharArray()))
        val cipher = Cipher.getInstance(algorithm)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val encrypted = cipher.doFinal(keyPair.private.encoded)
        val encryptedInfo = EncryptedPrivateKeyInfo(cipher.parameters, encrypted)
        return pem("ENCRYPTED PRIVATE KEY", encryptedInfo.encoded)
    }

    fun jwksJson(kid: String, keyPair: KeyPair): String {
        val publicKey = keyPair.public as RSAPublicKey
        return """
            {
              "keys": [
                {
                  "kty": "RSA",
                  "kid": "$kid",
                  "alg": "RS256",
                  "use": "sig",
                  "n": "${base64UrlUnsigned(publicKey.modulus)}",
                  "e": "${base64UrlUnsigned(publicKey.publicExponent)}"
                }
              ]
            }
        """.trimIndent()
    }

    private fun pem(label: String, encoded: ByteArray): String {
        val body = Base64.getMimeEncoder(64, "\n".toByteArray()).encodeToString(encoded)
        return "-----BEGIN $label-----\n$body\n-----END $label-----\n"
    }

    private fun base64UrlUnsigned(value: BigInteger): String {
        val bytes = value.toByteArray().dropWhile { it == 0.toByte() }.toByteArray()
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }
}
