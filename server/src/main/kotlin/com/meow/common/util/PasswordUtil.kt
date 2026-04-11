package com.meow.common.util

import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Component

@Component
class PasswordUtil(private val passwordEncoder: PasswordEncoder) {
    fun encode(rawPassword: String): String = passwordEncoder.encode(rawPassword)

    fun matches(rawPassword: String, encodedPassword: String): Boolean =
        passwordEncoder.matches(rawPassword, encodedPassword)
}
