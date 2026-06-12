package com.meow.gateway.query

import java.time.OffsetDateTime

data class FindAuthoringTutorialDetailQuery(
    val tutorialId: Long,
    val actorUserId: Long,
    val actorIsAdmin: Boolean,
)

data class ListMyTutorialsQuery(
    val actorUserId: Long,
    val actorIsAdmin: Boolean,
    val status: String?,
    val reviewStatus: String?,
    val keyword: String?,
    val page: Int,
    val size: Int,
    val sort: String,
)

data class AuthoringTutorialDetailSnapshot(
    val id: Long,
    val communityId: Long,
    val communityName: String?,
    val communitySlug: String?,
    val authorUserId: Long,
    val title: String,
    val summary: String?,
    val coverUrl: String?,
    val sourceUrl: String?,
    val publicSourceUrl: String?,
    val status: String,
    val reviewStatus: String,
    val rejectedReason: String?,
    val publishedAt: OffsetDateTime?,
    val deletedAt: OffsetDateTime?,
    val cover: ResourceSnapshot?,
    val source: ResourceSnapshot?,
    val primaryVideo: AuthoringPrimaryVideoSnapshot?,
    val tracks: List<AuthoringTrackSnapshot>,
    val createdAt: OffsetDateTime?,
    val updatedAt: OffsetDateTime?,
)

data class AuthoringPrimaryVideoSnapshot(
    val id: Long,
    val title: String?,
    val role: String?,
    val sortOrder: Int?,
    val sourceUrl: String?,
    val playbackUrl: String?,
    val posterUrl: String?,
    val playbackType: String?,
    val durationMs: Long?,
    val width: Int?,
    val height: Int?,
    val status: String,
    val mediaSubmittedAt: OffsetDateTime?,
    val mediaCompletedAt: OffsetDateTime?,
    val createdAt: OffsetDateTime?,
    val updatedAt: OffsetDateTime?,
)

data class AuthoringTrackSnapshot(
    val id: Long?,
    val videoId: Long,
    val language: String,
    val label: String?,
    val kind: String,
    val isDefault: Boolean,
    val rawUrl: String?,
    val vttUrl: String?,
    val status: String,
    val createdAt: OffsetDateTime?,
    val updatedAt: OffsetDateTime?,
)

sealed interface FindAuthoringTutorialDetailResult {
    data class Found(val detail: AuthoringTutorialDetailSnapshot) : FindAuthoringTutorialDetailResult
    data object NotFound : FindAuthoringTutorialDetailResult
    data object Forbidden : FindAuthoringTutorialDetailResult
}

fun DataQuery.findAuthoringTutorialDetail(query: FindAuthoringTutorialDetailQuery): FindAuthoringTutorialDetailResult =
    authoringReader.findAuthoringTutorialDetail(query)

fun DataQuery.listMyTutorials(query: ListMyTutorialsQuery): PageResult<AuthoringTutorialDetailSnapshot> =
    authoringReader.listMyTutorials(query)
