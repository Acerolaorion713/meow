package com.meow.review.service

import com.meow.common.exception.ApiErrorCodes
import com.meow.common.exception.BusinessException
import com.meow.common.util.SecurityUtil
import com.meow.gateway.DataGateway
import com.meow.gateway.query.AdminReviewRecordSnapshot
import com.meow.gateway.query.AdminReviewTutorialSnapshot
import com.meow.gateway.query.FindAdminReviewDetailQuery
import com.meow.gateway.query.FindUsersByIdsQuery
import com.meow.gateway.query.ListAdminReviewRecordsQuery
import com.meow.gateway.query.ListAdminReviewsQuery
import com.meow.gateway.query.UserAccountSnapshot
import com.meow.gateway.query.findAdminReviewDetail
import com.meow.gateway.query.findUsersByIds
import com.meow.gateway.query.getAdminReviewOverview
import com.meow.gateway.query.listAdminReviewRecords
import com.meow.gateway.query.listAdminReviews
import com.meow.oss.security.PrivateReadUrlSigner
import com.meow.resource.service.StorageObjectClient
import com.meow.review.dto.AdminCheckStatusDTO
import com.meow.review.dto.AdminParsedStepDTO
import com.meow.review.dto.AdminReviewCommunityDTO
import com.meow.review.dto.AdminReviewDetailDTO
import com.meow.review.dto.AdminReviewListItemDTO
import com.meow.review.dto.AdminReviewOverviewDTO
import com.meow.review.dto.AdminReviewRecordDTO
import com.meow.review.dto.AdminReviewSourceDTO
import com.meow.review.dto.AdminReviewTutorialDTO
import com.meow.review.dto.AdminReviewUserDTO
import com.meow.review.dto.AdminReviewVideoDTO
import com.meow.review.dto.AdminReviewVideoSummaryDTO
import com.meow.review.dto.AdminStepContentStatsDTO
import com.meow.review.dto.AdminStepTimestampDTO
import com.meow.review.dto.AdminStepsCheckDTO
import com.meow.review.dto.AdminStructureCheckDTO
import com.meow.review.dto.AdminStructureIssueDTO
import com.meow.review.dto.AdminSubtitleCheckDTO
import com.meow.review.dto.AdminVideoTrackDTO
import com.meow.tutorial.dto.PageResponse
import org.springframework.stereotype.Service

@Service
class AdminReviewService(
    private val dataGateway: DataGateway,
    private val storageObjectClient: StorageObjectClient,
    private val privateReadUrlSigner: PrivateReadUrlSigner,
) {
    fun overview(): AdminReviewOverviewDTO {
        requireAdmin()
        val overview = dataGateway.query.getAdminReviewOverview()
        return AdminReviewOverviewDTO(overview.pendingCount, overview.approvedCount, overview.rejectedCount, overview.delistedCount)
    }

    fun list(view: String?, reviewStatus: String?, keyword: String?, page: Int, size: Int, sort: String): PageResponse<AdminReviewListItemDTO> {
        requireAdmin()
        val normalizedView = normalizeView(view)
        val normalizedStatus = when {
            normalizedView == "DELISTED" -> null
            normalizedView in REVIEW_SCOPE -> normalizedView
            else -> normalizeReviewStatus(reviewStatus)
        }
        val normalizedKeyword = keyword?.trim()?.takeIf { it.isNotBlank() }?.also { if (it.length > 100) invalid("keyword is invalid") }
        if (page < 1 || size !in 1..100) invalid("page or size is invalid")
        if (sort !in SORTS) invalid("sort is invalid")
        val result = dataGateway.query.listAdminReviews(ListAdminReviewsQuery(normalizedStatus, normalizedView, normalizedKeyword, page, size, sort))
        val authors = users(result.items.map { it.authorUserId }.toSet())
        return PageResponse(
            items = result.items.mapNotNull { it.toListItem(authors[it.authorUserId]) },
            page = result.page,
            size = result.size,
            total = result.total,
            hasNext = result.page.toLong() * result.size < result.total,
        )
    }

    fun detail(tutorialId: Long): AdminReviewDetailDTO {
        requireAdmin()
        val snapshot = requireReviewDetail(tutorialId)
        val sourceText = readSource(snapshot)
        val authors = users((listOf(snapshot.authorUserId) + snapshot.reviewActorIds()).toSet())
        val creator = authors[snapshot.authorUserId] ?: throw BusinessException(ApiErrorCodes.NOT_FOUND, "creator not found")
        val records = dataGateway.query.listAdminReviewRecords(ListAdminReviewRecordsQuery(tutorialId))
        return AdminReviewDetailDTO(
            tutorial = snapshot.toTutorialDto(),
            creator = creator.toDto(),
            community = snapshot.toCommunityDto(),
            video = snapshot.toVideoDto(),
            source = snapshot.toSourceDto(),
            structureCheck = analyze(sourceText, requireNotNull(snapshot.primaryVideo.durationMs), snapshot.hasReadyVtt(), !snapshot.coverUrl.isNullOrBlank()),
            reviewRecords = records.toDtos(authors + users(records.map { it.actorUserId }.toSet())),
        )
    }

    fun structureCheck(tutorialId: Long): AdminStructureCheckDTO {
        requireAdmin()
        val snapshot = requireReviewDetail(tutorialId)
        return analyze(readSource(snapshot), requireNotNull(snapshot.primaryVideo.durationMs), snapshot.hasReadyVtt(), !snapshot.coverUrl.isNullOrBlank())
    }

    fun records(tutorialId: Long): List<AdminReviewRecordDTO> {
        requireAdmin()
        requireReviewScope(tutorialId)
        val records = dataGateway.query.listAdminReviewRecords(ListAdminReviewRecordsQuery(tutorialId))
        return records.toDtos(users(records.map { it.actorUserId }.toSet()))
    }

    private fun requireReviewScope(tutorialId: Long): AdminReviewTutorialSnapshot =
        dataGateway.query.findAdminReviewDetail(FindAdminReviewDetailQuery(tutorialId))
            ?.takeIf {
                (it.status != "ARCHIVED" && it.status != "DELETED" && it.reviewStatus in REVIEW_SCOPE) ||
                    (it.status == "DELETED" && it.reviewStatus == "APPROVED")
            }
            ?: throw BusinessException(ApiErrorCodes.NOT_FOUND, "tutorial not found")

    private fun requireReviewDetail(tutorialId: Long): AdminReviewTutorialSnapshot {
        val snapshot = requireReviewScope(tutorialId)
        if (snapshot.primaryVideo.status == "PROCESSING") throw BusinessException(ApiErrorCodes.RESOURCE_PROCESSING, "resource processing")
        if (snapshot.primaryVideo.status != "READY") throw BusinessException(ApiErrorCodes.RESOURCE_NOT_READY, "primary video must be READY")
        if (snapshot.primaryVideo.playbackUrl.isNullOrBlank()) throw BusinessException(ApiErrorCodes.RESOURCE_NOT_READY, "playbackUrl is not ready")
        if (snapshot.primaryVideo.durationMs == null) throw BusinessException(ApiErrorCodes.RESOURCE_NOT_READY, "duration is not ready")
        if (snapshot.sourceUrl.isNullOrBlank() || snapshot.source?.status != "READY") throw BusinessException(ApiErrorCodes.RESOURCE_NOT_READY, "source not ready")
        return snapshot
    }

    private fun readSource(snapshot: AdminReviewTutorialSnapshot): String =
        try {
            storageObjectClient.readText(requireNotNull(snapshot.sourceUrl), MAX_SOURCE_BYTES)
        } catch (ex: BusinessException) {
            throw BusinessException(ApiErrorCodes.RESOURCE_NOT_READY, ex.message ?: "source not readable")
        }

    private fun AdminReviewTutorialSnapshot.toListItem(author: UserAccountSnapshot?): AdminReviewListItemDTO? {
        val video = primaryVideo
        if (author == null || video.status != "READY" || video.playbackUrl.isNullOrBlank() || video.durationMs == null) return null
        return AdminReviewListItemDTO(
            id = id,
            title = title,
            summary = summary,
            coverUrl = coverUrl,
            status = status,
            reviewStatus = reviewStatus,
            submittedAt = submittedAt?.toString(),
            reviewedAt = reviewedAt?.toString() ?: latestReviewRecordAt?.toString(),
            rejectedReason = rejectedReason,
            publishedAt = publishedAt?.toString(),
            deletedAt = deletedAt?.toString(),
            canRestore = isAdminDelisted(),
            updatedAt = requireNotNull(updatedAt).toString(),
            creator = author.toDto(),
            community = toCommunityDto(),
            primaryVideo = AdminReviewVideoSummaryDTO(video.id, video.playbackType, video.durationMs, video.posterUrl),
            hasSource = !sourceUrl.isNullOrBlank() && source?.status == "READY",
            hasSubtitle = hasReadyVtt(),
        )
    }

    private fun AdminReviewTutorialSnapshot.toTutorialDto() = AdminReviewTutorialDTO(
        id = id,
        title = title,
        summary = summary,
        coverUrl = coverUrl,
        status = status,
        reviewStatus = reviewStatus,
        submittedAt = submittedAt?.toString(),
        reviewedAt = reviewedAt?.toString() ?: latestReviewRecordAt?.toString(),
        rejectedReason = rejectedReason,
        publishedAt = publishedAt?.toString(),
        deletedAt = deletedAt?.toString(),
        canRestore = isAdminDelisted(),
        createdAt = requireNotNull(createdAt).toString(),
        updatedAt = requireNotNull(updatedAt).toString(),
    )

    private fun AdminReviewTutorialSnapshot.toCommunityDto() = AdminReviewCommunityDTO(communityId, communityName, communitySlug)

    private fun AdminReviewTutorialSnapshot.toVideoDto() = AdminReviewVideoDTO(
        id = primaryVideo.id,
        playbackType = primaryVideo.playbackType,
        playbackUrl = signPrivateReadUrlIfNeeded(requireNotNull(primaryVideo.playbackUrl)),
        posterUrl = primaryVideo.posterUrl?.let { signPrivateReadUrlIfNeeded(it) },
        durationMs = requireNotNull(primaryVideo.durationMs),
        width = primaryVideo.width,
        height = primaryVideo.height,
        tracks = tracks.filter { it.kind == "SUBTITLE" && it.status == "READY" && !it.vttUrl.isNullOrBlank() }.map {
            AdminVideoTrackDTO(
                id = it.id,
                label = it.label ?: it.language,
                srclang = it.language,
                url = signPrivateReadUrlIfNeeded(requireNotNull(it.vttUrl)),
                default = it.isDefault,
            )
        },
    )

    private fun AdminReviewTutorialSnapshot.toSourceDto() = AdminReviewSourceDTO(
        url = signPrivateReadUrlIfNeeded(requireNotNull(sourceUrl)),
        contentType = source?.contentType ?: "text/markdown",
        sha256 = source?.sha256,
        updatedAt = source?.updatedAt?.toString() ?: updatedAt?.toString(),
    )

    private fun List<AdminReviewRecordSnapshot>.toDtos(users: Map<Long, UserAccountSnapshot>) =
        map { record ->
            AdminReviewRecordDTO(
                id = record.id,
                action = record.action,
                reason = record.reason,
                actor = (users[record.actorUserId] ?: missingUser(record.actorUserId)).toDto(),
                createdAt = record.createdAt.toString(),
            )
        }

    private fun UserAccountSnapshot.toDto() = AdminReviewUserDTO(userId, username, nickname, avatarUrl)

    private fun users(ids: Set<Long>): Map<Long, UserAccountSnapshot> =
        if (ids.isEmpty()) emptyMap() else dataGateway.query.findUsersByIds(FindUsersByIdsQuery(ids))

    private fun missingUser(id: Long) = UserAccountSnapshot(id, "unknown", "unknown", "", null, null, "", "", 0, null, null)

    private fun AdminReviewTutorialSnapshot.reviewActorIds(): List<Long> =
        dataGateway.query.listAdminReviewRecords(ListAdminReviewRecordsQuery(id)).map { it.actorUserId }

    private fun AdminReviewTutorialSnapshot.hasReadyVtt(): Boolean =
        tracks.any { it.kind == "SUBTITLE" && it.status == "READY" && !it.vttUrl.isNullOrBlank() }

    private fun AdminReviewTutorialSnapshot.isAdminDelisted(): Boolean =
        status == "DELETED" && reviewStatus == "APPROVED" && deletedAt != null

    private fun normalizeReviewStatus(value: String?): String? {
        val normalized = value?.trim()?.takeIf { it.isNotBlank() } ?: "ALL"
        if (normalized == "ALL") return null
        if (normalized !in REVIEW_SCOPE) invalid("reviewStatus is invalid")
        return normalized
    }

    private fun normalizeView(value: String?): String? {
        val normalized = value?.trim()?.takeIf { it.isNotBlank() } ?: return null
        if (normalized !in setOf("ALL", "PENDING_REVIEW", "APPROVED", "REJECTED", "DELISTED")) invalid("view is invalid")
        return if (normalized == "ALL") null else normalized
    }

    private fun requireAdmin() {
        val loginUser = SecurityUtil.getCurrentLoginUser()
        if (loginUser.authorities.none { it.authority == "ROLE_ADMIN" }) {
            throw BusinessException(ApiErrorCodes.FORBIDDEN, "admin role is required")
        }
    }

    private fun invalid(message: String): Nothing = throw BusinessException(ApiErrorCodes.PARAM_INVALID, message)

    private fun signPrivateReadUrlIfNeeded(url: String): String {
        if (!url.startsWith("/file/private/")) return url
        val (bucket, key) = parseFileUrl(url)
        val (signature, expiresAt) = privateReadUrlSigner.createSignature(bucket, key, null)
        return "$url?expires=$expiresAt&sign=$signature"
    }

    private fun parseFileUrl(url: String): Pair<String, String> {
        val rest = url.removePrefix("/file/")
        return rest.substringBefore('/') to rest.substringAfter('/')
    }

    private fun analyze(text: String, durationMs: Long, hasReadySubtitle: Boolean, coverUploaded: Boolean): AdminStructureCheckDTO {
        val issues = mutableListOf<AdminStructureIssueDTO>()
        val steps = parseSteps(text, durationMs, issues)
        if (text.isBlank()) issues += issue("ERROR", "SOURCE_NOT_FOUND", "Markdown 内容为空。", null, null, suggestion = "请先保存一份 Markdown 草稿。")
        if (steps.isEmpty()) issues += issue("ERROR", "STEP_REQUIRED", "未检测到任何步骤标题。", null, null, suggestion = "请至少添加一个 `## 第一步`。")
        if (!coverUploaded) issues += issue("INFO", "COVER_NOT_UPLOADED", "cover is not uploaded", null, null)
        val firstError = issues.firstOrNull { it.level == "ERROR" }
        val counts = AdminStepsCheckDTO(
            total = steps.size,
            withTimestamp = steps.count { it.timestamp.status == "PARSED" },
            withoutTimestamp = steps.count { it.timestamp.status == "MISSING" },
            invalidTimestamp = steps.count { it.timestamp.status == "INVALID" },
            overlapped = steps.count { step -> step.issues.any { it.code == "STEP_TIME_OVERLAP" } },
            outOfRange = steps.count { it.timestamp.status == "OUT_OF_RANGE" },
            gaps = 0,
        )
        return AdminStructureCheckDTO(
            markdown = AdminCheckStatusDTO(if (firstError == null) "SUCCESS" else "FAILED", firstError?.message),
            steps = counts,
            subtitle = if (hasReadySubtitle) {
                AdminSubtitleCheckDTO("READY", "SUCCESS", "字幕可用")
            } else {
                AdminSubtitleCheckDTO("NOT_UPLOADED", "INFO", "未上传字幕，发布后不会显示字幕开关")
            },
            issues = issues,
            parsedSteps = steps,
        )
    }

    private fun parseSteps(text: String, durationMs: Long, issues: MutableList<AdminStructureIssueDTO>): List<AdminParsedStepDTO> {
        val lines = text.lines()
        val headings = lines.mapIndexedNotNull { index, line ->
            val trimmed = line.trimStart()
            if (trimmed.startsWith("##")) Heading(index, trimmed.removePrefix("##").trim().takeIf { it.isNotBlank() }) else null
        }
        var previousStep: AdminParsedStepDTO? = null
        return headings.mapIndexed { stepIndex, heading ->
            val next = headings.getOrNull(stepIndex + 1)?.lineIndex ?: lines.size
            val before = lines.take(heading.lineIndex)
            val block = findMetadataBlock(before)
            val content = lines.subList(heading.lineIndex + 1, next).joinToString("\n")
            val stepIssues = mutableListOf<AdminStructureIssueDTO>()
            val brief = block?.firstOrNull { it.trim().startsWith(">-") && it.trim().endsWith("<-") }?.trim()?.removePrefix(">-")?.removeSuffix("<-")?.trim()
            if (brief.isNullOrBlank()) {
                stepIssues += issue(
                    "INFO",
                    "STEP_BRIEF_EMPTY",
                    "第 ${stepIndex + 1} 步《${heading.title ?: "未命名步骤"}》缺少省流摘要，建议补充。",
                    stepIndex,
                    heading.title,
                    suggestion = "请在该步骤前的元信息块中补充 `>- 省流摘要 <-`。",
                )
            }
            val rawTimestamp = block?.firstOrNull { isTimestampCandidate(it.trim()) }?.trim()
                ?: OLD_TIMESTAMP.find(content)?.value
            val parsed = rawTimestamp?.let { parseTimestampRange(it.removePrefix("[").removeSuffix("]")) }
            val timestamp = when {
                rawTimestamp == null -> {
                    stepIssues += issue("WARNING", "STEP_TIMESTAMP_MISSING", "step timestamp is missing", stepIndex, heading.title)
                    AdminStepTimestampDTO(null, null, null, "MISSING")
                }
                parsed == null -> {
                    stepIssues += issue(
                        "ERROR",
                        "STEP_TIME_FORMAT_INVALID",
                        "时间戳格式无法解析：`${rawTimestamp}`。",
                        stepIndex,
                        heading.title,
                        suggestion = "请使用 `HH:mm:ss.SSS - HH:mm:ss.SSS` 格式。",
                    )
                    AdminStepTimestampDTO(rawTimestamp, null, null, "INVALID")
                }
                parsed.second < parsed.first -> {
                    stepIssues += issue(
                        "ERROR",
                        "STEP_TIME_REVERSED",
                        "结束时间 ${formatTimestamp(parsed.second)} 早于开始时间 ${formatTimestamp(parsed.first)}。",
                        stepIndex,
                        heading.title,
                        startTime = formatTimestamp(parsed.first),
                        endTime = formatTimestamp(parsed.second),
                        suggestion = "请将结束时间调整为大于或等于开始时间。",
                    )
                    AdminStepTimestampDTO(rawTimestamp, null, null, "INVALID")
                }
                parsed.first > durationMs || parsed.second > durationMs -> {
                    stepIssues += issue(
                        "ERROR",
                        "STEP_TIME_EXCEEDS_VIDEO_DURATION",
                        "结束时间 ${formatTimestamp(parsed.second)} 超过视频总时长 ${formatTimestamp(durationMs)}。",
                        stepIndex,
                        heading.title,
                        startTime = formatTimestamp(parsed.first),
                        endTime = formatTimestamp(parsed.second),
                        suggestion = "请将该步骤时间调整到视频时长范围内。",
                    )
                    AdminStepTimestampDTO(rawTimestamp, parsed.first, parsed.second, "OUT_OF_RANGE")
                }
                previousStep?.timestamp?.endMs != null && parsed.first < requireNotNull(previousStep?.timestamp?.endMs) -> {
                    val previous = requireNotNull(previousStep)
                    val previousEnd = requireNotNull(previous.timestamp.endMs)
                    stepIssues += issue(
                        "ERROR",
                        "STEP_TIME_OVERLAP",
                        "开始时间 ${formatTimestamp(parsed.first)} 早于第 ${previous.index + 1} 步《${previous.title ?: "未命名步骤"}》的结束时间 ${formatTimestamp(previousEnd)}，两个步骤时间范围发生重叠。",
                        stepIndex,
                        heading.title,
                        startTime = formatTimestamp(parsed.first),
                        endTime = formatTimestamp(parsed.second),
                        relatedStepIndex = previous.index,
                        relatedStepTitle = previous.title,
                        relatedStartTime = previous.timestamp.startMs?.let(::formatTimestamp),
                        relatedEndTime = formatTimestamp(previousEnd),
                        suggestion = "请调整当前步骤开始时间，或缩短上一个步骤结束时间。",
                    )
                    AdminStepTimestampDTO(rawTimestamp, parsed.first, parsed.second, "PARSED")
                }
                else -> {
                    AdminStepTimestampDTO(rawTimestamp, parsed.first, parsed.second, "PARSED")
                }
            }
            if (content.isBlank()) {
                stepIssues += issue(
                    "WARNING",
                    "STEP_EMPTY_CONTENT",
                    "第 ${stepIndex + 1} 步《${heading.title ?: "未命名步骤"}》正文为空，建议补充操作说明。",
                    stepIndex,
                    heading.title,
                    suggestion = "请补充该步骤的操作说明、注意事项或代码片段。",
                )
            }
            issues += stepIssues
            AdminParsedStepDTO(stepIndex, heading.title, brief, timestamp, contentStats(content), stepIssues).also { parsedStep ->
                if (timestamp.startMs != null && timestamp.endMs != null) previousStep = parsedStep
            }
        }
    }

    private fun findMetadataBlock(linesBeforeHeading: List<String>): List<String>? {
        val end = linesBeforeHeading.indexOfLast { it.trim() == "---" }
        if (end < 0) return null
        val start = linesBeforeHeading.subList(0, end).indexOfLast { it.trim() == "---" }
        if (start < 0) return null
        return linesBeforeHeading.subList(start + 1, end)
    }

    private fun isTimestampCandidate(line: String): Boolean =
        line.isNotBlank() && !line.startsWith(">-") && "-" in line && ":" in line && line.any { it.isDigit() }

    private fun parseTimestampRange(value: String): Pair<Long, Long>? {
        val match = TIMESTAMP.matchEntire(value.trim()) ?: return null
        val start = parseTimestampPart(match.groupValues[1]) ?: return null
        val end = parseTimestampPart(match.groupValues[2]) ?: return null
        return start to end
    }

    private fun parseTimestampPart(value: String): Long? {
        val parts = value.trim().split(":")
        if (parts.size !in 2..3) return null
        val secondsPieces = parts.last().split(".")
        if (secondsPieces.size > 2) return null
        val seconds = secondsPieces[0].toLongOrNull() ?: return null
        val millis = secondsPieces.getOrNull(1)?.padEnd(3, '0')?.take(3)?.toLongOrNull() ?: 0L
        if (seconds !in 0..59) return null
        return if (parts.size == 2) {
            val minutes = parts[0].toLongOrNull() ?: return null
            (minutes * 60 + seconds) * 1000 + millis
        } else {
            val hours = parts[0].toLongOrNull() ?: return null
            val minutes = parts[1].toLongOrNull() ?: return null
            if (minutes !in 0..59) return null
            (hours * 3600 + minutes * 60 + seconds) * 1000 + millis
        }
    }

    private fun contentStats(content: String) = AdminStepContentStatsDTO(
        codeBlockCount = Regex("```").findAll(content).count() / 2,
        imageCount = Regex("""!\[[^]]*]\([^)]+\)""").findAll(content).count(),
        linkCount = Regex("""(?<!!)\[[^]]+]\([^)]+\)""").findAll(content).count(),
        warningBlockCount = content.lines().count { it.trimStart().startsWith(">") },
    )

    private fun issue(
        level: String,
        code: String,
        message: String,
        stepIndex: Int?,
        stepTitle: String?,
        startTime: String? = null,
        endTime: String? = null,
        relatedStepIndex: Int? = null,
        relatedStepTitle: String? = null,
        relatedStartTime: String? = null,
        relatedEndTime: String? = null,
        suggestion: String? = null,
    ) = AdminStructureIssueDTO(level, code, message, stepIndex, stepTitle, startTime, endTime, relatedStepIndex, relatedStepTitle, relatedStartTime, relatedEndTime, suggestion)

    private fun formatTimestamp(ms: Long): String {
        val hours = ms / 3_600_000
        val minutes = (ms % 3_600_000) / 60_000
        val seconds = (ms % 60_000) / 1000
        val millis = ms % 1000
        return "%02d:%02d:%02d.%03d".format(hours, minutes, seconds, millis)
    }

    private data class Heading(val lineIndex: Int, val title: String?)

    private companion object {
        val REVIEW_SCOPE = setOf("PENDING_REVIEW", "APPROVED", "REJECTED")
        val SORTS = setOf("SUBMITTED_DESC", "SUBMITTED_ASC", "REVIEWED_DESC", "UPDATED_DESC")
        const val MAX_SOURCE_BYTES = 1024 * 1024L
        val TIMESTAMP = Regex("""\s*(\d{1,2}:\d{2}(?::\d{2})?(?:\.\d{1,3})?)\s*-\s*(\d{1,2}:\d{2}(?::\d{2})?(?:\.\d{1,3})?)\s*""")
        val OLD_TIMESTAMP = Regex("""\[(\d{1,2}:\d{2}(?::\d{2})?)\s*-\s*(\d{1,2}:\d{2}(?::\d{2})?)]""")
    }
}
