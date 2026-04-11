package com.meow.auth.enums

enum class TokenType {
    ACCESS,
    REFRESH;

    fun bearerValue(): String = "Bearer"
}
