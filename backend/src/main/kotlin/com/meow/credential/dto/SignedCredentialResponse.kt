package com.meow.credential.dto

data class SignedCredentialResponse(
    val token: String,
    val expiresAtEpochSecond: Long,
    val kid: String,
)
