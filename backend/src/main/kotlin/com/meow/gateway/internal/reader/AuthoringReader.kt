package com.meow.gateway.internal.reader

import com.meow.content.entity.Resources
import com.meow.content.entity.Tutorials
import com.meow.content.entity.VideoTracks
import com.meow.content.entity.Videos
import com.meow.gateway.internal.mapper.content.ResourcesMapper
import com.meow.gateway.internal.mapper.content.CommunitiesMapper
import com.meow.gateway.internal.mapper.content.TutorialsMapper
import com.meow.gateway.internal.mapper.content.VideoTracksMapper
import com.meow.gateway.internal.mapper.content.VideosMapper
import com.meow.gateway.query.AuthoringPrimaryVideoSnapshot
import com.meow.gateway.query.AuthoringTrackSnapshot
import com.meow.gateway.query.AuthoringTutorialDetailSnapshot
import com.meow.gateway.query.FindAuthoringTutorialDetailQuery
import com.meow.gateway.query.FindAuthoringTutorialDetailResult
import com.meow.gateway.query.ListMyTutorialsQuery
import com.meow.gateway.query.PageResult
import com.meow.gateway.query.ResourceSnapshot
import org.springframework.stereotype.Component

@Component
class AuthoringReader(
    private val tutorialsMapper: TutorialsMapper,
    private val videosMapper: VideosMapper,
    private val videoTracksMapper: VideoTracksMapper,
    private val resourcesMapper: ResourcesMapper,
    private val communitiesMapper: CommunitiesMapper,
) {
    fun findAuthoringTutorialDetail(query: FindAuthoringTutorialDetailQuery): FindAuthoringTutorialDetailResult {
        val tutorial = tutorialsMapper.findById(query.tutorialId)
            ?.takeIf { it.deletedAt == null && it.status != "DELETED" }
            ?: return FindAuthoringTutorialDetailResult.NotFound
        if (!query.actorIsAdmin && tutorial.authorUserId != query.actorUserId) {
            return FindAuthoringTutorialDetailResult.Forbidden
        }
        return FindAuthoringTutorialDetailResult.Found(toDetail(tutorial))
    }

    fun listMyTutorials(query: ListMyTutorialsQuery): PageResult<AuthoringTutorialDetailSnapshot> {
        val page = query.page.coerceAtLeast(1)
        val size = query.size.coerceIn(1, 100)
        val offset = (page - 1) * size
        val tutorials = tutorialsMapper.listAuthoringTutorials(
            authorUserId = query.actorUserId,
            status = query.status,
            reviewStatus = query.reviewStatus,
            keyword = query.keyword?.takeIf { it.isNotBlank() },
            includeAdminDelisted = false,
            sort = query.sort,
            offset = offset,
            limit = size,
        )
        val total = tutorialsMapper.countAuthoringTutorials(
            authorUserId = query.actorUserId,
            status = query.status,
            reviewStatus = query.reviewStatus,
            keyword = query.keyword?.takeIf { it.isNotBlank() },
            includeAdminDelisted = false,
        )
        return PageResult(page = page, size = size, total = total, items = tutorials.map { toDetail(it) })
    }

    private fun toDetail(tutorial: Tutorials): AuthoringTutorialDetailSnapshot {
        val primaryVideo = tutorial.primaryVideoId?.let { videosMapper.findById(it) }
            ?: requireNotNull(tutorial.id).let { videosMapper.findPrimaryByTutorialId(it) }
        val urls = buildSet {
            tutorial.coverUrl?.let(::add)
            tutorial.sourceUrl?.let(::add)
        }
        val resources = if (urls.isEmpty()) emptyMap() else resourcesMapper.findByUrls(urls.toList()).associateBy { it.url }
        val videoId = primaryVideo?.id
        val community = communitiesMapper.findById(tutorial.communityId)
            ?.takeIf { it.deletedAt == null && it.status != "DELETED" }
        return AuthoringTutorialDetailSnapshot(
            id = requireNotNull(tutorial.id),
            communityId = tutorial.communityId,
            communityName = community?.name,
            communitySlug = community?.slug,
            authorUserId = tutorial.authorUserId,
            title = tutorial.title,
            summary = tutorial.summary,
            coverUrl = tutorial.coverUrl,
            sourceUrl = tutorial.sourceUrl,
            publicSourceUrl = tutorial.publicSourceUrl,
            status = tutorial.status,
            reviewStatus = tutorial.reviewStatus,
            rejectedReason = tutorial.rejectedReason,
            publishedAt = tutorial.publishedAt,
            deletedAt = tutorial.deletedAt,
            cover = tutorial.coverUrl?.let { resources[it]?.toResourceSnapshot() ?: ResourceSnapshot(nullId(), it, "IMAGE", "TUTORIAL", requireNotNull(tutorial.id), null, null, null, "PUBLIC", "CREATED", tutorial.authorUserId, null, null, null) },
            source = tutorial.sourceUrl?.let { resources[it]?.toResourceSnapshot() ?: ResourceSnapshot(nullId(), it, "TUTORIAL_SOURCE", "TUTORIAL", requireNotNull(tutorial.id), null, null, null, "PRIVATE", "CREATED", tutorial.authorUserId, null, null, null) },
            primaryVideo = primaryVideo?.toPrimaryVideoSnapshot(),
            tracks = videoId?.let { videoTracksMapper.listByVideoId(it).map { track -> track.toTrackSnapshot() } }.orEmpty(),
            createdAt = tutorial.createdAt,
            updatedAt = tutorial.updatedAt,
        )
    }

    fun listProfileSubmissions(
        authorUserId: Long,
        status: String?,
        reviewStatus: String?,
        keyword: String?,
        sort: String,
        limit: Int,
        offset: Int,
    ): List<Tutorials> =
        tutorialsMapper.listAuthoringTutorials(
            authorUserId = authorUserId,
            status = status,
            reviewStatus = reviewStatus,
            keyword = keyword,
            includeAdminDelisted = false,
            sort = sort,
            offset = offset,
            limit = limit,
        )

    private fun nullId(): Long = 0L

    private fun Videos.toPrimaryVideoSnapshot() = AuthoringPrimaryVideoSnapshot(
        id = requireNotNull(id),
        title = title,
        role = role,
        sortOrder = sortOrder,
        sourceUrl = sourceUrl,
        playbackUrl = playbackUrl,
        posterUrl = posterUrl,
        playbackType = playbackType,
        durationMs = durationMs,
        width = width,
        height = height,
        status = status,
        mediaSubmittedAt = mediaSubmittedAt,
        mediaCompletedAt = mediaCompletedAt,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

    private fun VideoTracks.toTrackSnapshot() = AuthoringTrackSnapshot(
        id = id,
        videoId = videoId,
        language = language,
        label = label,
        kind = kind,
        isDefault = isDefault,
        rawUrl = rawUrl,
        vttUrl = vttUrl,
        status = status,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

    private fun Resources.toResourceSnapshot() = ResourceSnapshot(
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
