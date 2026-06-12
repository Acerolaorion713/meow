package com.meow.gateway.query

import java.time.OffsetDateTime

data class AdminReviewOverviewSnapshot(
    val pendingCount: Long,
    val approvedCount: Long,
    val rejectedCount: Long,
    val delistedCount: Long,
)

data class ListAdminReviewsQuery(
    val reviewStatus: String?,
    val view: String?,
    val keyword: String?,
    val page: Int,
    val size: Int,
    val sort: String,
)

data class FindAdminReviewDetailQuery(val tutorialId: Long)

data class ListAdminReviewRecordsQuery(val tutorialId: Long)

data class AdminReviewTutorialSnapshot(
    val id: Long,
    val communityId: Long,
    val communityName: String,
    val communitySlug: String,
    val authorUserId: Long,
    val title: String,
    val summary: String?,
    val coverUrl: String?,
    val sourceUrl: String?,
    val status: String,
    val reviewStatus: String,
    val reviewedAt: OffsetDateTime?,
    val rejectedReason: String?,
    val publishedAt: OffsetDateTime?,
    val deletedAt: OffsetDateTime?,
    val createdAt: OffsetDateTime?,
    val updatedAt: OffsetDateTime?,
    val submittedAt: OffsetDateTime?,
    val latestReviewRecordAt: OffsetDateTime?,
    val primaryVideo: AdminReviewVideoSnapshot,
    val source: ResourceSnapshot?,
    val tracks: List<AdminReviewTrackSnapshot>,
)

data class AdminReviewVideoSnapshot(
    val id: Long,
    val playbackType: String,
    val playbackUrl: String?,
    val posterUrl: String?,
    val durationMs: Long?,
    val width: Int?,
    val height: Int?,
    val status: String,
)

data class AdminReviewTrackSnapshot(
    val id: Long,
    val language: String,
    val label: String?,
    val kind: String,
    val isDefault: Boolean,
    val vttUrl: String?,
    val status: String,
)

data class AdminReviewRecordSnapshot(
    val id: Long,
    val action: String,
    val reason: String?,
    val actorUserId: Long,
    val createdAt: OffsetDateTime,
)

fun DataQuery.getAdminReviewOverview(): AdminReviewOverviewSnapshot =
    adminReviewReader.getOverview()

fun DataQuery.listAdminReviews(query: ListAdminReviewsQuery): PageResult<AdminReviewTutorialSnapshot> =
    adminReviewReader.listReviews(query)

fun DataQuery.findAdminReviewDetail(query: FindAdminReviewDetailQuery): AdminReviewTutorialSnapshot? =
    adminReviewReader.findDetail(query.tutorialId)

fun DataQuery.listAdminReviewRecords(query: ListAdminReviewRecordsQuery): List<AdminReviewRecordSnapshot> =
    adminReviewReader.listReviewRecords(query.tutorialId)
