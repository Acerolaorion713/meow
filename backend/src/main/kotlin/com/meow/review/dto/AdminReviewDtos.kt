package com.meow.review.dto

import com.meow.tutorial.dto.PageResponse

data class AdminReviewOverviewDTO(
    val pendingCount: Long,
    val approvedCount: Long,
    val rejectedCount: Long,
    val delistedCount: Long,
)

data class AdminReviewListItemDTO(
    val id: Long,
    val title: String,
    val summary: String?,
    val coverUrl: String?,
    val status: String,
    val reviewStatus: String,
    val submittedAt: String?,
    val reviewedAt: String?,
    val rejectedReason: String?,
    val publishedAt: String?,
    val deletedAt: String?,
    val canRestore: Boolean,
    val updatedAt: String,
    val creator: AdminReviewUserDTO,
    val community: AdminReviewCommunityDTO,
    val primaryVideo: AdminReviewVideoSummaryDTO,
    val hasSource: Boolean,
    val hasSubtitle: Boolean,
)

data class AdminReviewDetailDTO(
    val tutorial: AdminReviewTutorialDTO,
    val creator: AdminReviewUserDTO,
    val community: AdminReviewCommunityDTO,
    val video: AdminReviewVideoDTO,
    val source: AdminReviewSourceDTO,
    val structureCheck: AdminStructureCheckDTO,
    val reviewRecords: List<AdminReviewRecordDTO>,
)

data class AdminReviewTutorialDTO(
    val id: Long,
    val title: String,
    val summary: String?,
    val coverUrl: String?,
    val status: String,
    val reviewStatus: String,
    val submittedAt: String?,
    val reviewedAt: String?,
    val rejectedReason: String?,
    val publishedAt: String?,
    val deletedAt: String?,
    val canRestore: Boolean,
    val createdAt: String,
    val updatedAt: String,
)

data class AdminReviewUserDTO(
    val id: Long,
    val username: String,
    val nickname: String,
    val avatarUrl: String?,
)

data class AdminReviewCommunityDTO(
    val id: Long,
    val name: String,
    val slug: String,
)

data class AdminReviewVideoSummaryDTO(
    val id: Long,
    val playbackType: String,
    val durationMs: Long,
    val posterUrl: String? = null,
)

data class AdminReviewVideoDTO(
    val id: Long,
    val playbackType: String,
    val playbackUrl: String,
    val posterUrl: String?,
    val durationMs: Long,
    val width: Int?,
    val height: Int?,
    val tracks: List<AdminVideoTrackDTO>,
)

data class AdminVideoTrackDTO(
    val id: Long,
    val kind: String = "subtitles",
    val label: String,
    val srclang: String,
    val url: String,
    val format: String = "VTT",
    val default: Boolean,
)

data class AdminReviewSourceDTO(
    val url: String,
    val contentType: String?,
    val sha256: String?,
    val updatedAt: String?,
)

data class AdminStructureCheckDTO(
    val markdown: AdminCheckStatusDTO,
    val steps: AdminStepsCheckDTO,
    val subtitle: AdminSubtitleCheckDTO,
    val issues: List<AdminStructureIssueDTO>,
    val parsedSteps: List<AdminParsedStepDTO>,
)

data class AdminCheckStatusDTO(
    val status: String,
    val message: String?,
)

data class AdminStepsCheckDTO(
    val total: Int,
    val withTimestamp: Int,
    val withoutTimestamp: Int,
    val invalidTimestamp: Int,
    val overlapped: Int,
    val outOfRange: Int,
    val gaps: Int,
)

data class AdminSubtitleCheckDTO(
    val status: String,
    val level: String,
    val message: String,
)

data class AdminStructureIssueDTO(
    val level: String,
    val code: String,
    val message: String,
    val stepIndex: Int?,
    val stepTitle: String?,
    val startTime: String? = null,
    val endTime: String? = null,
    val relatedStepIndex: Int? = null,
    val relatedStepTitle: String? = null,
    val relatedStartTime: String? = null,
    val relatedEndTime: String? = null,
    val suggestion: String? = null,
)

data class AdminParsedStepDTO(
    val index: Int,
    val title: String?,
    val brief: String?,
    val timestamp: AdminStepTimestampDTO,
    val contentStats: AdminStepContentStatsDTO,
    val issues: List<AdminStructureIssueDTO>,
)

data class AdminStepTimestampDTO(
    val raw: String?,
    val startMs: Long?,
    val endMs: Long?,
    val status: String,
)

data class AdminStepContentStatsDTO(
    val codeBlockCount: Int,
    val imageCount: Int,
    val linkCount: Int,
    val warningBlockCount: Int,
)

data class AdminReviewRecordDTO(
    val id: Long,
    val action: String,
    val reason: String?,
    val actor: AdminReviewUserDTO,
    val createdAt: String,
)

typealias AdminReviewPageDTO = PageResponse<AdminReviewListItemDTO>
