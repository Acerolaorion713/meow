package com.meow.credential.dto

data class IssueResourceCredentialRequest(
    val action: String,
    val bucket: String,
    val key: String,
    val subject: String,
    val purpose: String,
    val audience: String = "meow-oss",
    val expireSeconds: Long? = null,
)
