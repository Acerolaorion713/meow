package com.meow.gateway.internal.reader

import com.meow.gateway.internal.mapper.content.CommentsMapper
import com.meow.gateway.internal.mapper.content.TutorialsMapper
import com.meow.gateway.internal.mapper.content.VideoTracksMapper
import com.meow.gateway.internal.mapper.content.VideosMapper
import com.meow.gateway.query.FindMediaWorkspaceQuery
import com.meow.content.entity.Communities
import com.meow.gateway.query.CommunityTutorial
import com.meow.gateway.query.HomeTutorialSnapshot
import com.meow.gateway.query.MediaWorkspaceSnapshot
import com.meow.gateway.query.TutorialAccessSnapshot
import com.meow.gateway.query.WorkspaceTrackSnapshot
import com.meow.gateway.query.WorkspaceTutorialSnapshot
import com.meow.gateway.query.WorkspaceVideoSnapshot
import org.springframework.stereotype.Component

@Component
class WorkspaceReader(
    private val tutorialsMapper: TutorialsMapper,
    private val videosMapper: VideosMapper,
    private val videoTracksMapper: VideoTracksMapper,
    private val commentsMapper: CommentsMapper,
) {
    fun findMediaWorkspace(query: FindMediaWorkspaceQuery): MediaWorkspaceSnapshot? {
        val tutorial = tutorialsMapper.findById(query.tutorialId) ?: return null
        val video = tutorial.primaryVideoId?.let { videosMapper.findById(it) }
            ?: videosMapper.findPrimaryByTutorialId(query.tutorialId)
        return MediaWorkspaceSnapshot(
            tutorial = WorkspaceTutorialSnapshot(
                id = requireNotNull(tutorial.id),
                title = tutorial.title,
                summary = tutorial.summary,
                coverUrl = tutorial.coverUrl,
                sourceUrl = tutorial.sourceUrl,
                publicSourceUrl = tutorial.publicSourceUrl,
                sourceUpdatedAt = tutorial.publicSourceUpdatedAt ?: tutorial.sourceUpdatedAt,
                publishedAt = tutorial.publishedAt,
                status = tutorial.status,
                reviewStatus = tutorial.reviewStatus,
                deleted = tutorial.deletedAt != null,
                authorUserId = tutorial.authorUserId,
            ),
            video = video?.let {
                val ready = it.status == "READY"
                WorkspaceVideoSnapshot(
                    id = requireNotNull(it.id),
                    status = it.status,
                    playbackType = it.playbackType,
                    playbackUrl = it.playbackUrl.takeIf { ready },
                    posterUrl = it.posterUrl.takeIf { ready },
                    durationMs = it.durationMs,
                    tracks = if (ready) {
                        videoTracksMapper.listByVideoId(requireNotNull(it.id))
                            .filter { track -> track.kind == "SUBTITLE" && track.status == "READY" && !track.vttUrl.isNullOrBlank() }
                            .map { track -> WorkspaceTrackSnapshot(track.language, track.label, track.kind, requireNotNull(track.vttUrl)) }
                    } else {
                        emptyList()
                    },
                )
            },
        )
    }

    fun listHomeTutorials(keyword: String?, sort: String?, offset: Int, limit: Int): List<HomeTutorialSnapshot> {
        val tutorials = tutorialsMapper.listPublishedPlayableCandidates(keyword, sort ?: "RECOMMENDED", offset, limit)
        return toHomeTutorialSnapshots(tutorials)
    }

    fun findPlayableHomeTutorialsByIds(tutorialIds: List<Long>): Map<Long, HomeTutorialSnapshot> {
        if (tutorialIds.isEmpty()) return emptyMap()
        return toHomeTutorialSnapshots(tutorialsMapper.findPublishedPlayableByIds(tutorialIds.distinct()))
            .associateBy { it.id }
    }

    private fun toHomeTutorialSnapshots(tutorials: List<com.meow.content.entity.Tutorials>): List<HomeTutorialSnapshot> {
        if (tutorials.isEmpty()) return emptyList()
        val tutorialIds = tutorials.map { requireNotNull(it.id) }
        val videos = videosMapper.findReadyPrimaryByTutorialIds(tutorialIds).associateBy { requireNotNull(it.tutorialId) }
        return tutorials.mapNotNull { tutorial ->
            val tutorialId = requireNotNull(tutorial.id)
            val video = videos[tutorialId] ?: return@mapNotNull null
            HomeTutorialSnapshot(
                id = tutorialId,
                title = tutorial.title,
                summary = tutorial.summary,
                coverUrl = tutorial.coverUrl,
                authorUserId = tutorial.authorUserId,
                publishedAt = tutorial.publishedAt,
                videoId = requireNotNull(video.id),
                playbackUrl = video.playbackUrl,
                posterUrl = video.posterUrl,
                durationMs = video.durationMs,
            )
        }
    }

    fun countHomeTutorials(keyword: String?): Long = tutorialsMapper.countPublishedCandidates(keyword)

    fun countPublishedApprovedByCommunityIds(communityIds: Set<Long>): Map<Long, Long> =
        if (communityIds.isEmpty()) emptyMap() else tutorialsMapper.countPublishedApprovedByCommunityIds(communityIds.toList())
            .associate { it.communityId to it.count }

    fun latestPublishedAtByCommunityIds(communityIds: Set<Long>): Map<Long, java.time.OffsetDateTime> =
        if (communityIds.isEmpty()) emptyMap() else tutorialsMapper.latestPublishedAtByCommunityIds(communityIds.toList())
            .associate { it.communityId to it.latestPublishedAt }

    fun countPublishedApprovedAllActiveCommunities(): Long = tutorialsMapper.countPublishedApprovedAllActiveCommunities()

    fun listCommunityTutorials(community: Communities, offset: Int, limit: Int): List<CommunityTutorial> {
        val communityId = requireNotNull(community.id)
        val tutorials = tutorialsMapper.listPublishedApprovedByCommunityId(communityId, limit, offset)
        if (tutorials.isEmpty()) return emptyList()
        val videos = videosMapper.findReadyPrimaryByTutorialIds(tutorials.map { requireNotNull(it.id) })
            .associateBy { requireNotNull(it.tutorialId) }
        return tutorials.map { tutorial ->
            val tutorialId = requireNotNull(tutorial.id)
            CommunityTutorial(
                id = tutorialId,
                title = tutorial.title,
                summary = tutorial.summary,
                coverUrl = tutorial.coverUrl,
                authorUserId = tutorial.authorUserId,
                publishedAt = tutorial.publishedAt,
                durationMs = videos[tutorialId]?.durationMs,
                communityId = communityId,
                communitySlug = community.slug,
                communityName = community.name,
            )
        }
    }

    fun countCommunityTutorials(communityId: Long): Long = tutorialsMapper.countPublishedApprovedByCommunityId(communityId)

    fun countComments(tutorialIds: Set<Long>): Map<Long, Long> =
        if (tutorialIds.isEmpty()) emptyMap() else commentsMapper.countByTutorialIds(tutorialIds.toList()).associate { it.tutorialId to it.count }

    fun listTopLevelComments(tutorialId: Long, page: Int, size: Int): List<com.meow.content.entity.Comments> =
        commentsMapper.listTopLevelNormal(tutorialId, (page - 1) * size, size)

    fun countTopLevelComments(tutorialId: Long): Long =
        commentsMapper.countTopLevelNormal(tutorialId)

    fun listReplies(rootIds: Set<Long>): List<com.meow.content.entity.Comments> =
        if (rootIds.isEmpty()) emptyList() else commentsMapper.listNormalRepliesByRootIds(rootIds.toList())

    fun countReplies(rootIds: Set<Long>): Map<Long, Long> =
        if (rootIds.isEmpty()) emptyMap() else commentsMapper.countRepliesByRootIds(rootIds.toList()).associate { it.commentId to it.count }

    fun findTutorialAccess(tutorialId: Long): TutorialAccessSnapshot? =
        tutorialsMapper.findById(tutorialId)?.let {
            val video = it.primaryVideoId?.let(videosMapper::findById)
            TutorialAccessSnapshot(
                id = requireNotNull(it.id),
                status = it.status,
                reviewStatus = it.reviewStatus,
                deleted = it.deletedAt != null,
                publiclyPlayable = it.deletedAt == null &&
                    it.status == "PUBLISHED" &&
                    it.reviewStatus == "APPROVED" &&
                    video?.tutorialId == it.id &&
                    video?.role == "PRIMARY" &&
                    video?.status == "READY" &&
                    !video?.playbackUrl.isNullOrBlank() &&
                    video?.deletedAt == null,
            )
        }

    fun countAuthoringTutorials(authorUserId: Long, status: String?, reviewStatus: String?, keyword: String?): Long =
        tutorialsMapper.countAuthoringTutorials(authorUserId, status, reviewStatus, keyword, includeAdminDelisted = status == null)

    fun listPublishedTutorialsByAuthor(authorUserId: Long, keyword: String?, sort: String, limit: Int, offset: Int): List<com.meow.content.entity.Tutorials> =
        tutorialsMapper.listPublishedByAuthorUserId(authorUserId, keyword, sort, limit, offset)

    fun countPublishedTutorialsByAuthor(authorUserId: Long, keyword: String?): Long =
        tutorialsMapper.countPublishedByAuthorUserId(authorUserId, keyword)

    fun findTutorialsByIds(ids: Set<Long>): Map<Long, com.meow.content.entity.Tutorials> =
        if (ids.isEmpty()) emptyMap() else tutorialsMapper.findByIds(ids.toList()).associateBy { requireNotNull(it.id) }

    fun findVideosByIds(ids: Set<Long>): Map<Long, com.meow.content.entity.Videos> =
        if (ids.isEmpty()) emptyMap() else videosMapper.findByIds(ids.toList()).associateBy { requireNotNull(it.id) }

    fun findTutorialIdsByKeyword(keyword: String): List<Long> =
        tutorialsMapper.findIdsByKeyword(keyword)
}
