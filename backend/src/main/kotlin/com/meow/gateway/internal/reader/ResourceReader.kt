package com.meow.gateway.internal.reader

import com.meow.content.entity.ResourceUploadSessions
import com.meow.content.entity.Resources
import com.meow.content.entity.Tutorials
import com.meow.content.entity.Videos
import com.meow.gateway.internal.mapper.content.ResourceUploadSessionsMapper
import com.meow.gateway.internal.mapper.content.ResourcesMapper
import com.meow.gateway.internal.mapper.content.TutorialsMapper
import com.meow.gateway.internal.mapper.content.VideosMapper
import com.meow.gateway.query.FindResourceByIdQuery
import com.meow.gateway.query.FindResourceByUrlQuery
import com.meow.gateway.query.FindResourcesByUrlsQuery
import com.meow.gateway.query.FindUploadSessionQuery
import com.meow.gateway.query.FindUploadTutorialQuery
import com.meow.gateway.query.FindUploadVideoQuery
import com.meow.gateway.query.ResourceSnapshot
import com.meow.gateway.query.UploadSessionSnapshot
import com.meow.gateway.query.UploadTutorialSnapshot
import com.meow.gateway.query.UploadVideoSnapshot
import org.springframework.stereotype.Component

@Component
class ResourceReader(
    private val tutorialsMapper: TutorialsMapper,
    private val videosMapper: VideosMapper,
    private val resourcesMapper: ResourcesMapper,
    private val uploadSessionsMapper: ResourceUploadSessionsMapper,
) {
    fun findTutorialForUpload(query: FindUploadTutorialQuery): UploadTutorialSnapshot? =
        tutorialsMapper.findById(query.tutorialId)?.toSnapshot()

    fun findVideoForUpload(query: FindUploadVideoQuery): UploadVideoSnapshot? =
        videosMapper.findById(query.videoId)?.toSnapshot()

    fun findUploadSession(query: FindUploadSessionQuery): UploadSessionSnapshot? =
        uploadSessionsMapper.findById(query.uploadSessionId)?.toSnapshot()

    fun findResourceById(query: FindResourceByIdQuery): ResourceSnapshot? =
        resourcesMapper.findById(query.resourceId)?.toSnapshot()

    fun findResourceByUrl(query: FindResourceByUrlQuery): ResourceSnapshot? =
        resourcesMapper.findByUrl(query.url)?.toSnapshot()

    fun findResourcesByUrls(query: FindResourcesByUrlsQuery): Map<String, ResourceSnapshot> {
        if (query.urls.isEmpty()) return emptyMap()
        return resourcesMapper.findByUrls(query.urls.toList()).map { it.toSnapshot() }.associateBy { it.url }
    }

    private fun Tutorials.toSnapshot() = UploadTutorialSnapshot(
        id = requireNotNull(id),
        communityId = communityId,
        authorUserId = authorUserId,
        title = title,
        summary = summary,
        status = status,
        reviewStatus = reviewStatus,
        primaryVideoId = primaryVideoId,
    )

    private fun Videos.toSnapshot() = UploadVideoSnapshot(
        id = requireNotNull(id),
        tutorialId = requireNotNull(tutorialId) { "video.tutorialId is null" },
        status = status,
        sourceUrl = sourceUrl,
    )

    private fun ResourceUploadSessions.toSnapshot() = UploadSessionSnapshot(
        uploadSessionId = id,
        resourceId = resourceId,
        userId = userId,
        resourceType = resourceType,
        ownerType = ownerType,
        ownerId = ownerId,
        purpose = purpose,
        url = url,
        fileName = fileName,
        contentType = contentType,
        sizeBytes = sizeBytes,
        sha256 = sha256,
        status = status,
        writeTokenExpiresAt = writeTokenExpiresAt,
        expiresAt = requireNotNull(expiresAt),
        completedAt = completedAt,
        canceledAt = canceledAt,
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
