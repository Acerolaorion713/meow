package com.meow.gateway.query

import java.time.OffsetDateTime

data class FindUploadTutorialQuery(val tutorialId: Long)
data class FindUploadVideoQuery(val videoId: Long)
data class FindUploadSessionQuery(val uploadSessionId: String)
data class FindResourceByIdQuery(val resourceId: Long)
data class FindResourceByUrlQuery(val url: String)
data class FindResourcesByUrlsQuery(val urls: Set<String>)

data class UploadTutorialSnapshot(
    val id: Long,
    val communityId: Long,
    val authorUserId: Long,
    val title: String,
    val summary: String?,
    val status: String,
    val reviewStatus: String,
    val primaryVideoId: Long?,
)

data class UploadVideoSnapshot(
    val id: Long,
    val tutorialId: Long,
    val status: String,
    val sourceUrl: String?,
)

data class UploadSessionSnapshot(
    val uploadSessionId: String,
    val resourceId: Long?,
    val userId: Long,
    val resourceType: String,
    val ownerType: String,
    val ownerId: Long,
    val purpose: String,
    val url: String,
    val fileName: String?,
    val contentType: String?,
    val sizeBytes: Long?,
    val sha256: String?,
    val status: String,
    val writeTokenExpiresAt: OffsetDateTime?,
    val expiresAt: OffsetDateTime,
    val completedAt: OffsetDateTime?,
    val canceledAt: OffsetDateTime?,
)

data class ResourceSnapshot(
    val id: Long,
    val url: String,
    val resourceType: String,
    val ownerType: String,
    val ownerId: Long,
    val contentType: String?,
    val sizeBytes: Long?,
    val sha256: String?,
    val visibility: String,
    val status: String,
    val createdBy: Long,
    val createdAt: OffsetDateTime?,
    val updatedAt: OffsetDateTime?,
    val deletedAt: OffsetDateTime?,
)

fun DataQuery.findTutorialForUpload(query: FindUploadTutorialQuery): UploadTutorialSnapshot? =
    resourceReader.findTutorialForUpload(query)

fun DataQuery.findVideoForUpload(query: FindUploadVideoQuery): UploadVideoSnapshot? =
    resourceReader.findVideoForUpload(query)

fun DataQuery.findUploadSession(query: FindUploadSessionQuery): UploadSessionSnapshot? =
    resourceReader.findUploadSession(query)

fun DataQuery.findResourceById(query: FindResourceByIdQuery): ResourceSnapshot? =
    resourceReader.findResourceById(query)

fun DataQuery.findResourceByUrl(query: FindResourceByUrlQuery): ResourceSnapshot? =
    resourceReader.findResourceByUrl(query)

fun DataQuery.findResourcesByUrls(query: FindResourcesByUrlsQuery): Map<String, ResourceSnapshot> =
    resourceReader.findResourcesByUrls(query)
