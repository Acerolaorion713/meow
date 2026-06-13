package com.meow.gateway.internal.reader

import com.meow.content.entity.Resources
import com.meow.content.entity.TutorialReviewRecords
import com.meow.content.entity.Tutorials
import com.meow.content.entity.VideoTracks
import com.meow.content.entity.Videos
import com.meow.gateway.internal.mapper.content.CommunitiesMapper
import com.meow.gateway.internal.mapper.content.ResourcesMapper
import com.meow.gateway.internal.mapper.content.TutorialReviewRecordsMapper
import com.meow.gateway.internal.mapper.content.TutorialsMapper
import com.meow.gateway.internal.mapper.content.VideoTracksMapper
import com.meow.gateway.internal.mapper.content.VideosMapper
import com.meow.gateway.internal.mapper.identity.UserMapper
import com.meow.gateway.query.AdminReviewOverviewSnapshot
import com.meow.gateway.query.AdminReviewRecordSnapshot
import com.meow.gateway.query.AdminReviewTrackSnapshot
import com.meow.gateway.query.AdminReviewTutorialSnapshot
import com.meow.gateway.query.AdminReviewVideoSnapshot
import com.meow.gateway.query.ListAdminReviewsQuery
import com.meow.gateway.query.PageResult
import com.meow.gateway.query.ResourceSnapshot
import org.springframework.stereotype.Component

@Component
class AdminReviewReader(
    private val tutorialsMapper: TutorialsMapper,
    private val communitiesMapper: CommunitiesMapper,
    private val videosMapper: VideosMapper,
    private val videoTracksMapper: VideoTracksMapper,
    private val resourcesMapper: ResourcesMapper,
    private val reviewRecordsMapper: TutorialReviewRecordsMapper,
    private val userMapper: UserMapper,
) {
    fun getOverview(): AdminReviewOverviewSnapshot {
        val row = tutorialsMapper.adminReviewOverview()
        return AdminReviewOverviewSnapshot(row.pendingCount, row.approvedCount, row.rejectedCount, row.delistedCount)
    }

    fun listReviews(query: ListAdminReviewsQuery): PageResult<AdminReviewTutorialSnapshot> {
        val offset = (query.page - 1) * query.size
        val authorIds = query.keyword?.takeIf { it.isNotBlank() }
            ?.let { userMapper.searchByUsernameOrNickname(it, 200).mapNotNull { user -> user.id } }
            .orEmpty()
        val tutorials = tutorialsMapper.listAdminReviews(
            reviewStatus = query.reviewStatus,
            view = query.view,
            keyword = query.keyword,
            authorUserIds = authorIds,
            sort = query.sort,
            limit = query.size,
            offset = offset,
        )
        val total = tutorialsMapper.countAdminReviews(query.reviewStatus, query.view, query.keyword, authorIds)
        return PageResult(query.page, query.size, total, toSnapshots(tutorials))
    }

    fun findDetail(tutorialId: Long): AdminReviewTutorialSnapshot? {
        val tutorial = tutorialsMapper.findById(tutorialId) ?: return null
        return toSnapshots(listOf(tutorial)).firstOrNull()
    }

    fun listReviewRecords(tutorialId: Long): List<AdminReviewRecordSnapshot> =
        reviewRecordsMapper.listByTutorialId(tutorialId).map { it.toSnapshot() }

    private fun toSnapshots(tutorials: List<Tutorials>): List<AdminReviewTutorialSnapshot> {
        if (tutorials.isEmpty()) return emptyList()
        val tutorialIds = tutorials.mapNotNull { it.id }
        val submittedAt = reviewRecordsMapper.latestActionAtByTutorialIds(tutorialIds, "SUBMIT").associate { it.tutorialId to it.createdAt }
        val reviewedAt = reviewRecordsMapper.latestReviewedAtByTutorialIds(tutorialIds).associate { it.tutorialId to it.createdAt }
        return tutorials.mapNotNull { tutorial ->
            val tutorialId = tutorial.id ?: return@mapNotNull null
            val community = communitiesMapper.findById(tutorial.communityId) ?: return@mapNotNull null
            val video = tutorial.primaryVideoId?.let { videosMapper.findById(it) } ?: videosMapper.findPrimaryByTutorialId(tutorialId)
            val tracks = video?.id?.let { videoTracksMapper.listByVideoId(it) }.orEmpty()
            val source = tutorial.sourceUrl?.let { resourcesMapper.findByUrl(it) }
            AdminReviewTutorialSnapshot(
                id = tutorialId,
                communityId = tutorial.communityId,
                communityName = community.name,
                communitySlug = community.slug,
                authorUserId = tutorial.authorUserId,
                title = tutorial.title,
                summary = tutorial.summary,
                coverUrl = tutorial.coverUrl,
                sourceUrl = tutorial.sourceUrl,
                status = tutorial.status,
                reviewStatus = tutorial.reviewStatus,
                reviewedAt = tutorial.reviewedAt,
                rejectedReason = tutorial.rejectedReason,
                publishedAt = tutorial.publishedAt,
                deletedAt = tutorial.deletedAt,
                createdAt = tutorial.createdAt,
                updatedAt = tutorial.updatedAt,
                submittedAt = submittedAt[tutorialId] ?: tutorial.updatedAt,
                latestReviewRecordAt = reviewedAt[tutorialId],
                primaryVideo = video?.toSnapshot() ?: AdminReviewVideoSnapshot(0, "HLS", null, null, null, null, null, "MISSING"),
                source = source?.toSnapshot(),
                tracks = tracks.map { it.toSnapshot() },
            )
        }
    }

    private fun Videos.toSnapshot() = AdminReviewVideoSnapshot(
        id = requireNotNull(id),
        playbackType = playbackType,
        playbackUrl = playbackUrl,
        posterUrl = posterUrl,
        durationMs = durationMs,
        width = width,
        height = height,
        status = status,
    )

    private fun VideoTracks.toSnapshot() = AdminReviewTrackSnapshot(
        id = requireNotNull(id),
        language = language,
        label = label,
        kind = kind,
        isDefault = isDefault,
        vttUrl = vttUrl,
        status = status,
    )

    private fun TutorialReviewRecords.toSnapshot() = AdminReviewRecordSnapshot(
        id = requireNotNull(id),
        action = action,
        reason = reason,
        actorUserId = actorUserId,
        createdAt = requireNotNull(createdAt),
    )

    private fun Resources.toSnapshot() = ResourceSnapshot(
        id = requireNotNull(id),
        url = url,
        resourceType = resourceType,
        ownerType = ownerType,
        ownerId = ownerId,
        contentType = contentType,
        sizeBytes = sizeBytes,
        sha256 = sha256,
        visibility = visibility,
        status = status,
        createdBy = createdBy,
        createdAt = createdAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
    )
}
