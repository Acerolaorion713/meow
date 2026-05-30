package com.meow.tutorial.authoring.dto

data class CreateTutorialDraftRequest(
    val communityId: Long?,
    val title: String?,
    val summary: String? = null,
)

data class UpdateTutorialDraftRequest(
    val communityId: Long? = null,
    val title: String? = null,
    val summary: String? = null,
)

data class RejectTutorialReviewRequest(
    val reason: String? = null,
)

data class SubmitReviewResponse(
    val tutorialId: Long,
    val status: String,
    val reviewStatus: String,
)

data class AuthoringTutorialListResponse(
    val items: List<AuthoringTutorialDetailResponse>,
    val page: Int,
    val size: Int,
    val total: Long,
    val hasNext: Boolean,
)

data class AuthoringTutorialDetailResponse(
    val id: Long,
    val communityId: Long,
    val authorUserId: Long,
    val title: String,
    val summary: String?,
    val status: String,
    val reviewStatus: String,
    val rejectedReason: String?,
    val cover: AuthoringResourceRef?,
    val source: AuthoringResourceRef?,
    val primaryVideo: AuthoringPrimaryVideo?,
    val tracks: List<AuthoringTrack>,
    val createdAt: String?,
    val updatedAt: String?,
)

data class AuthoringResourceRef(
    val resourceId: Long?,
    val url: String,
    val status: String?,
    val contentType: String?,
    val sha256: String?,
)

data class AuthoringPrimaryVideo(
    val id: Long,
    val sourceUrl: String?,
    val playbackUrl: String?,
    val posterUrl: String?,
    val status: String,
)

data class AuthoringTrack(
    val id: Long?,
    val language: String,
    val label: String?,
    val kind: String,
    val rawUrl: String?,
    val vttUrl: String?,
    val status: String,
)
