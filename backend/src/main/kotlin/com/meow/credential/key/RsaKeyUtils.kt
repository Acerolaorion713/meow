package com.meow.credential.key

import java.security.KeyFactory
import java.security.PrivateKey
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.EncryptedPrivateKeyInfo
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object RsaKeyUtils {
    private const val PRIVATE_KEY_BEGIN = "-----BEGIN PRIVATE KEY-----"
    private const val PRIVATE_KEY_END = "-----END PRIVATE KEY-----"
    private const val ENCRYPTED_PRIVATE_KEY_BEGIN = "-----BEGIN ENCRYPTED PRIVATE KEY-----"
    private const val ENCRYPTED_PRIVATE_KEY_END = "-----END ENCRYPTED PRIVATE KEY-----"

    fun parsePkcs8PrivateKey(pem: String, passphrase: String): PrivateKey {
        val trimmed = pem.trim()
        return when {
            trimmed.contains(ENCRYPTED_PRIVATE_KEY_BEGIN) -> parseEncryptedPkcs8(trimmed, passphrase)
            trimmed.contains(PRIVATE_KEY_BEGIN) -> parseUnencryptedPkcs8(trimmed)
            else -> throw IllegalArgumentException("Credential private key must be PKCS#8 PEM")
        }
    }

    private fun parseUnencryptedPkcs8(pem: String): PrivateKey {
        val encoded = decodePem(pem, PRIVATE_KEY_BEGIN, PRIVATE_KEY_END)
        return generatePrivate(encoded)
    }

    private fun parseEncryptedPkcs8(pem: String, passphrase: String): PrivateKey {
        if (passphrase.isBlank()) {
            throw IllegalArgumentException("Credential private key passphrase is required for encrypted PKCS#8 key")
        }
        val encoded = decodePem(pem, ENCRYPTED_PRIVATE_KEY_BEGIN, ENCRYPTED_PRIVATE_KEY_END)
        try {
            val encryptedPrivateKeyInfo = EncryptedPrivateKeyInfo(encoded)
            val secretKeyFactory = SecretKeyFactory.getInstance(encryptedPrivateKeyInfo.algName)
            val secretKey = secretKeyFactory.generateSecret(PBEKeySpec(passphrase.toCharArray()))
            val cipher = Cipher.getInstance(encryptedPrivateKeyInfo.algName)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, encryptedPrivateKeyInfo.algParameters)
            return generatePrivate(encryptedPrivateKeyInfo.getKeySpec(cipher).encoded)
        } catch (ex: Exception) {
            return try {
                decryptPbes2(encoded, passphrase)
            } catch (fallback: Exception) {
                throw IllegalArgumentException("Unable to decrypt credential private key with configured passphrase", fallback)
            }
        }
    }

    private fun decryptPbes2(encoded: ByteArray, passphrase: String): PrivateKey {
        val root = DerReader(encoded).readSequence()
        val algorithm = root.readSequence()
        val algorithmOid = algorithm.readOid()
        if (algorithmOid != OID_PBES2) {
            throw IllegalArgumentException("Unsupported encrypted private key algorithm")
        }
        val params = algorithm.readSequence()
        val kdf = params.readSequence()
        if (kdf.readOid() != OID_PBKDF2) {
            throw IllegalArgumentException("Unsupported encrypted private key KDF")
        }
        val kdfParams = kdf.readSequence()
        val salt = kdfParams.readOctetString()
        val iterations = kdfParams.readInteger()
        var keyLengthBytes: Int? = null
        if (kdfParams.hasRemaining() && kdfParams.peekTag() == TAG_INTEGER) {
            keyLengthBytes = kdfParams.readInteger()
        }
        var prf = "PBKDF2WithHmacSHA1"
        if (kdfParams.hasRemaining()) {
            val prfParams = kdfParams.readSequence()
            prf = when (prfParams.readOid()) {
                OID_HMAC_SHA1 -> "PBKDF2WithHmacSHA1"
                OID_HMAC_SHA224 -> "PBKDF2WithHmacSHA224"
                OID_HMAC_SHA256 -> "PBKDF2WithHmacSHA256"
                OID_HMAC_SHA384 -> "PBKDF2WithHmacSHA384"
                OID_HMAC_SHA512 -> "PBKDF2WithHmacSHA512"
                else -> throw IllegalArgumentException("Unsupported encrypted private key PRF")
            }
        }

        val encryptionScheme = params.readSequence()
        val encryptionOid = encryptionScheme.readOid()
        val (cipherName, defaultKeyLengthBytes) = when (encryptionOid) {
            OID_AES_128_CBC -> "AES/CBC/PKCS5Padding" to 16
            OID_AES_192_CBC -> "AES/CBC/PKCS5Padding" to 24
            OID_AES_256_CBC -> "AES/CBC/PKCS5Padding" to 32
            else -> throw IllegalArgumentException("Unsupported encrypted private key cipher")
        }
        val iv = encryptionScheme.readOctetString()
        val encryptedData = root.readOctetString()
        val derivedKey = SecretKeyFactory.getInstance(prf)
            .generateSecret(PBEKeySpec(passphrase.toCharArray(), salt, iterations, (keyLengthBytes ?: defaultKeyLengthBytes) * 8))
            .encoded
        val cipher = Cipher.getInstance(cipherName)
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(derivedKey, "AES"), javax.crypto.spec.IvParameterSpec(iv))
        return generatePrivate(cipher.doFinal(encryptedData))
    }

    private fun decodePem(pem: String, begin: String, end: String): ByteArray {
        val body = pem
            .replace(begin, "")
            .replace(end, "")
            .replace(Regex("\\s"), "")
            .trim()
        if (body.isBlank()) {
            throw IllegalArgumentException("Credential private key PEM is empty")
        }
        return try {
            Base64.getDecoder().decode(body)
        } catch (ex: IllegalArgumentException) {
            throw IllegalArgumentException("Credential private key PEM is not valid base64", ex)
        }
    }

    private fun generatePrivate(encoded: ByteArray): PrivateKey {
        return try {
            KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(encoded))
        } catch (ex: Exception) {
            throw IllegalArgumentException("Credential private key must be an RSA PKCS#8 key", ex)
        }
    }

    private class DerReader(private val data: ByteArray) {
        private var offset: Int = 0

        fun hasRemaining(): Boolean = offset < data.size

        fun peekTag(): Int = data[offset].toInt() and 0xff

        fun readSequence(): DerReader {
            return DerReader(readValue(TAG_SEQUENCE))
        }

        fun readOctetString(): ByteArray = readValue(TAG_OCTET_STRING)

        fun readInteger(): Int {
            val bytes = readValue(TAG_INTEGER)
            var value = 0
            for (byte in bytes) {
                value = (value shl 8) or (byte.toInt() and 0xff)
            }
            return value
        }

        fun readOid(): String {
            val bytes = readValue(TAG_OBJECT_IDENTIFIER)
            if (bytes.isEmpty()) {
                throw IllegalArgumentException("Invalid ASN.1 object identifier")
            }
            val values = mutableListOf<Int>()
            values += (bytes[0].toInt() and 0xff) / 40
            values += (bytes[0].toInt() and 0xff) % 40
            var value = 0
            for (i in 1 until bytes.size) {
                val current = bytes[i].toInt() and 0xff
                value = (value shl 7) or (current and 0x7f)
                if ((current and 0x80) == 0) {
                    values += value
                    value = 0
                }
            }
            return values.joinToString(".")
        }

        private fun readValue(expectedTag: Int): ByteArray {
            val tag = readByte()
            if (tag != expectedTag) {
                throw IllegalArgumentException("Unexpected ASN.1 tag")
            }
            val length = readLength()
            if (offset + length > data.size) {
                throw IllegalArgumentException("Invalid ASN.1 length")
            }
            val value = data.copyOfRange(offset, offset + length)
            offset += length
            return value
        }

        private fun readByte(): Int {
            if (offset >= data.size) {
                throw IllegalArgumentException("Unexpected end of ASN.1 data")
            }
            return data[offset++].toInt() and 0xff
        }

        private fun readLength(): Int {
            val first = readByte()
            if ((first and 0x80) == 0) {
                return first
            }
            val byteCount = first and 0x7f
            if (byteCount == 0 || byteCount > 4) {
                throw IllegalArgumentException("Invalid ASN.1 length")
            }
            var length = 0
            repeat(byteCount) {
                length = (length shl 8) or readByte()
            }
            return length
        }
    }

    private const val TAG_INTEGER = 0x02
    private const val TAG_OCTET_STRING = 0x04
    private const val TAG_OBJECT_IDENTIFIER = 0x06
    private const val TAG_SEQUENCE = 0x30
    private const val OID_PBES2 = "1.2.840.113549.1.5.13"
    private const val OID_PBKDF2 = "1.2.840.113549.1.5.12"
    private const val OID_HMAC_SHA1 = "1.2.840.113549.2.7"
    private const val OID_HMAC_SHA224 = "1.2.840.113549.2.8"
    private const val OID_HMAC_SHA256 = "1.2.840.113549.2.9"
    private const val OID_HMAC_SHA384 = "1.2.840.113549.2.10"
    private const val OID_HMAC_SHA512 = "1.2.840.113549.2.11"
    private const val OID_AES_128_CBC = "2.16.840.1.101.3.4.1.2"
    private const val OID_AES_192_CBC = "2.16.840.1.101.3.4.1.22"
    private const val OID_AES_256_CBC = "2.16.840.1.101.3.4.1.42"
}
