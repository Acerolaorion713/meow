package com.meow.credential.key

import com.meow.credential.config.CredentialProperties
import java.nio.charset.StandardCharsets
import java.security.PrivateKey
import org.springframework.core.io.DefaultResourceLoader
import org.springframework.core.io.Resource
import org.springframework.stereotype.Component

@Component
class CredentialPrivateKeyProvider(
    private val properties: CredentialProperties,
) {
    private val resourceLoader = DefaultResourceLoader()

    private val loadedPrivateKey: PrivateKey by lazy {
        val pem = resolvePrivateKeyPem(properties.privateKeyPem)
        RsaKeyUtils.parsePkcs8PrivateKey(pem, properties.privateKeyPassphrase)
    }

    fun getPrivateKey(): PrivateKey = loadedPrivateKey

    private fun resolvePrivateKeyPem(value: String): String {
        val trimmed = value.trim()
        if (trimmed.isBlank()) {
            throw IllegalStateException("Credential private key is missing")
        }
        val resource = resolveResource(trimmed)
        return if (resource != null && resource.exists()) {
            resource.inputStream.use { it.readBytes().toString(StandardCharsets.UTF_8) }
        } else {
            trimmed
        }
    }

    private fun resolveResource(value: String): Resource? {
        if (value.startsWith("classpath:") || value.startsWith("file:")) {
            return resourceLoader.getResource(value)
        }
        val pathResource = resourceLoader.getResource("file:$value")
        return if (pathResource.exists()) pathResource else null
    }
}
