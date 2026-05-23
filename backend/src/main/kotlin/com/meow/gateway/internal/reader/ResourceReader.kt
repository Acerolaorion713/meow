package com.meow.gateway.internal.reader

import com.meow.content.entity.ResourceUploadSessions
import com.meow.content.entity.Tutorials
import com.meow.content.entity.Videos
import com.meow.gateway.internal.mapper.content.ResourceUploadSessionsMapper
import com.meow.gateway.internal.mapper.content.TutorialsMapper
import com.meow.gateway.internal.mapper.content.VideosMapper
import com.meow.gateway.query.FindUploadSessionQuery
import com.meow.gateway.query.FindUploadTutorialQuery
import com.meow.gateway.query.FindUploadVideoQuery
import com.meow.gateway.query.UploadSessionSnapshot
import com.meow.gateway.query.UploadTutorialSnapshot
import com.meow.gateway.query.UploadVideoSnapshot
import org.springframework.stereotype.Component

@Component
class ResourceReader(
    private val tutorialsMapper: TutorialsMapper,
    private val videosMapper: VideosMapper,
    private val uploadSessionsMapper: ResourceUploadSessionsMapper,
) {
    fun findTutorialForUpload(query: FindUploadTutorialQuery): UploadTutorialSnapshot? =
        tutorialsMapper.findById(query.tutorialId)?.toSnapshot()

    fun findVideoForUpload(query: FindUploadVideoQuery): UploadVideoSnapshot? =
        videosMapper.findById(query.videoId)?.toSnapshot()

    fun findUploadSession(query: FindUploadSessionQuery): UploadSessionSnapshot? =
        uploadSessionsMapper.findById(query.uploadSessionId)?.toSnapshot()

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
}
