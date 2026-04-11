package com.meow.common.util

import java.nio.charset.StandardCharsets
import java.security.MessageDigest

object TokenHashUtil {
    fun sha256(token: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = digest.digest(token.toByteArray(StandardCharsets.UTF_8))
        return hash.joinToString("") { "%02x".format(it) }
    }
}
