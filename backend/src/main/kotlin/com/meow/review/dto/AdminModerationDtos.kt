package com.meow.review.dto

data class ModerationReasonRequest(
    val reason: String? = null,
)

data class TutorialModerationStateResponse(
    val id: Long,
    val status: String,
    val reviewStatus: String,
    val deletedAt: String?,
    val publishedAt: String? = null,
    val canRestore: Boolean,
)

data class AdminUserStatusResponse(
    val id: Long,
    val username: String,
    val nickname: String,
    val status: String,
)
