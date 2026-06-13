package com.meow.gateway.internal.tx

import com.meow.content.entity.ResourceUploadSessions
import com.meow.content.entity.Resources
import com.meow.content.entity.TutorialReviewRecords
import com.meow.content.entity.VideoTracks
import com.meow.content.entity.Videos
import com.meow.content.entity.Comments
import com.meow.gateway.internal.mapper.content.CommentsMapper
import com.meow.gateway.internal.mapper.content.ResourceUploadSessionsMapper
import com.meow.gateway.internal.mapper.content.ResourcesMapper
import com.meow.gateway.internal.mapper.content.TutorialReviewRecordsMapper
import com.meow.gateway.internal.mapper.content.TutorialsMapper
import com.meow.gateway.internal.mapper.content.VideoTracksMapper
import com.meow.gateway.internal.mapper.content.VideosMapper
import com.meow.gateway.transaction.ApproveTutorialReviewCommand
import com.meow.gateway.transaction.ApproveTutorialReviewResult
import com.meow.gateway.transaction.CancelUploadSessionCommand
import com.meow.gateway.transaction.CancelUploadSessionResult
import com.meow.gateway.transaction.CompleteUploadSessionCommand
import com.meow.gateway.transaction.CompleteUploadSessionResult
import com.meow.gateway.transaction.CreateSourceVideoUploadSessionCommand
import com.meow.gateway.transaction.CreateSubtitleUploadSessionCommand
import com.meow.gateway.transaction.CreateAvatarUploadSessionCommand
import com.meow.gateway.transaction.CreateCommentCommand
import com.meow.gateway.transaction.CreateCommentResult
import com.meow.gateway.transaction.CreateProfileBackgroundUploadSessionCommand
import com.meow.gateway.transaction.CreateTutorialAssetUploadSessionCommand
import com.meow.gateway.transaction.DeleteCommentCommand
import com.meow.gateway.transaction.DeleteCommentResult
import com.meow.gateway.transaction.CreateUploadSessionResult
import com.meow.gateway.transaction.DeleteResourceCommand
import com.meow.gateway.transaction.DeleteResourceResult
import com.meow.gateway.transaction.UploadSessionCreatedResult
import java.time.OffsetDateTime
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.dao.DuplicateKeyException
import org.springframework.stereotype.Component
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.TransactionStatus
import org.springframework.transaction.support.TransactionTemplate

@Component
class ResourceTxExecutor(
    @Qualifier("contentTransactionManager") transactionManager: PlatformTransactionManager,
    private val tutorialsMapper: TutorialsMapper,
    private val videosMapper: VideosMapper,
    private val videoTracksMapper: VideoTracksMapper,
    private val resourcesMapper: ResourcesMapper,
    private val uploadSessionsMapper: ResourceUploadSessionsMapper,
    private val reviewRecordsMapper: TutorialReviewRecordsMapper,
    private val commentsMapper: CommentsMapper,
) {
    private val template = TransactionTemplate(transactionManager)

    fun createSourceVideoUploadSession(command: CreateSourceVideoUploadSessionCommand): CreateUploadSessionResult = inTransaction {
        val tutorial = tutorialsMapper.findById(command.tutorialId)
            ?: return@inTransaction CreateUploadSessionResult.TutorialNotFound
        if (!tutorial.canEnterAuthoringEditMode()) {
            return@inTransaction CreateUploadSessionResult.StatusInvalid
        }
        val video = if (command.videoId != null) {
            videosMapper.findById(command.videoId)?.takeIf { it.tutorialId == command.tutorialId }
                ?: return@inTransaction CreateUploadSessionResult.VideoNotFound
        } else {
            tutorial.primaryVideoId?.let { videosMapper.findById(it) }
                ?: videosMapper.findPrimaryByTutorialId(command.tutorialId)
                ?: Videos(
                    tutorialId = command.tutorialId,
                    role = "PRIMARY",
                    sortOrder = 0,
                    playbackType = "HLS",
                    status = "CREATED",
                ).also {
                    videosMapper.insert(it)
                    tutorialsMapper.updatePrimaryVideo(command.tutorialId, requireNotNull(it.id))
                }
        }
        if (tutorial.primaryVideoId == null && video.id != null) {
            tutorialsMapper.updatePrimaryVideo(command.tutorialId, requireNotNull(video.id))
        }
        val videoId = requireNotNull(video.id)
        val uploadUrl = "/file/private/videos/$videoId/raw/source.${command.extension}"
        val resource = findOrCreateResource(
            url = uploadUrl,
            resourceType = "VIDEO",
            ownerType = "VIDEO",
            ownerId = videoId,
            visibility = "PRIVATE",
            fileName = command.fileName,
            contentType = command.contentType,
            sizeBytes = command.sizeBytes,
            sha256 = command.sha256,
            createdBy = command.userId,
        )
        uploadSessionsMapper.insert(
            ResourceUploadSessions(
                id = command.uploadSessionId,
                resourceId = requireNotNull(resource.id),
                userId = command.userId,
                resourceType = "VIDEO",
                ownerType = "VIDEO",
                ownerId = videoId,
                purpose = "upload_source_video",
                url = uploadUrl,
                fileName = command.fileName,
                contentType = command.contentType,
                sizeBytes = command.sizeBytes,
                sha256 = command.sha256,
                writeTokenExpiresAt = command.writeTokenExpiresAt,
                expiresAt = command.expiresAt,
            )
        )
        CreateUploadSessionResult.Created(UploadSessionCreatedResult(command.uploadSessionId, requireNotNull(resource.id), "VIDEO", videoId, uploadUrl))
    }

    fun createSubtitleUploadSession(command: CreateSubtitleUploadSessionCommand): CreateUploadSessionResult = inTransaction {
        val video = videosMapper.findById(command.videoId)
            ?: return@inTransaction CreateUploadSessionResult.VideoNotFound
        val tutorial = video.tutorialId?.let { tutorialsMapper.findById(it) }
            ?: return@inTransaction CreateUploadSessionResult.TutorialNotFound
        if (!tutorial.canEnterAuthoringEditMode()) {
            return@inTransaction CreateUploadSessionResult.StatusInvalid
        }
        val existingTrack = videoTracksMapper.findByVideoLanguageKind(command.videoId, command.language, "SUBTITLE")
        if (existingTrack == null) {
            videoTracksMapper.insert(
                VideoTracks(
                    videoId = command.videoId,
                    language = command.language,
                    label = command.label ?: command.language,
                    kind = "SUBTITLE",
                    status = "CREATED",
                )
            )
        }
        val resource = findOrCreateResource(
            url = command.uploadUrl,
            resourceType = "SUBTITLE",
            ownerType = "VIDEO",
            ownerId = command.videoId,
            visibility = "PRIVATE",
            fileName = command.fileName,
            contentType = command.contentType,
            sizeBytes = command.sizeBytes,
            sha256 = command.sha256,
            createdBy = command.userId,
        )
        uploadSessionsMapper.insert(
            ResourceUploadSessions(
                id = command.uploadSessionId,
                resourceId = requireNotNull(resource.id),
                userId = command.userId,
                resourceType = "SUBTITLE",
                ownerType = "VIDEO",
                ownerId = command.videoId,
                purpose = "upload_subtitle",
                url = command.uploadUrl,
                fileName = command.fileName,
                contentType = command.contentType,
                sizeBytes = command.sizeBytes,
                sha256 = command.sha256,
                writeTokenExpiresAt = command.writeTokenExpiresAt,
                expiresAt = command.expiresAt,
            )
        )
        CreateUploadSessionResult.Created(UploadSessionCreatedResult(command.uploadSessionId, requireNotNull(resource.id), "VIDEO", command.videoId, command.uploadUrl))
    }

    fun createTutorialAssetUploadSession(command: CreateTutorialAssetUploadSessionCommand): CreateUploadSessionResult = inTransaction {
        val tutorial = tutorialsMapper.findById(command.tutorialId)
            ?: return@inTransaction CreateUploadSessionResult.TutorialNotFound
        if (!tutorial.canEnterAuthoringEditMode()) {
            return@inTransaction CreateUploadSessionResult.StatusInvalid
        }
        val resource = findOrCreateResource(
            url = command.uploadUrl,
            resourceType = command.resourceType,
            ownerType = "TUTORIAL",
            ownerId = command.tutorialId,
            visibility = command.visibility,
            fileName = command.fileName,
            contentType = command.contentType,
            sizeBytes = command.sizeBytes,
            sha256 = command.sha256,
            createdBy = command.userId,
        )
        uploadSessionsMapper.insert(
            ResourceUploadSessions(
                id = command.uploadSessionId,
                resourceId = requireNotNull(resource.id),
                userId = command.userId,
                resourceType = command.resourceType,
                ownerType = "TUTORIAL",
                ownerId = command.tutorialId,
                purpose = command.purpose,
                url = command.uploadUrl,
                fileName = command.fileName,
                contentType = command.contentType,
                sizeBytes = command.sizeBytes,
                sha256 = command.sha256,
                writeTokenExpiresAt = command.writeTokenExpiresAt,
                expiresAt = command.expiresAt,
            )
        )
        CreateUploadSessionResult.Created(UploadSessionCreatedResult(command.uploadSessionId, requireNotNull(resource.id), "TUTORIAL", command.tutorialId, command.uploadUrl))
    }

    fun createAvatarUploadSession(command: CreateAvatarUploadSessionCommand): CreateUploadSessionResult = inTransaction {
        val resource = findOrCreateResource(
            url = command.uploadUrl,
            resourceType = "AVATAR",
            ownerType = "USER",
            ownerId = command.ownerUserId,
            visibility = "PUBLIC",
            fileName = command.fileName,
            contentType = command.contentType,
            sizeBytes = command.sizeBytes,
            sha256 = command.sha256,
            createdBy = command.userId,
        )
        uploadSessionsMapper.insert(
            ResourceUploadSessions(
                id = command.uploadSessionId,
                resourceId = requireNotNull(resource.id),
                userId = command.userId,
                resourceType = "AVATAR",
                ownerType = "USER",
                ownerId = command.ownerUserId,
                purpose = "upload_avatar",
                url = command.uploadUrl,
                fileName = command.fileName,
                contentType = command.contentType,
                sizeBytes = command.sizeBytes,
                sha256 = command.sha256,
                writeTokenExpiresAt = command.writeTokenExpiresAt,
                expiresAt = command.expiresAt,
            )
        )
        CreateUploadSessionResult.Created(UploadSessionCreatedResult(command.uploadSessionId, requireNotNull(resource.id), "USER", command.ownerUserId, command.uploadUrl))
    }

    fun createProfileBackgroundUploadSession(command: CreateProfileBackgroundUploadSessionCommand): CreateUploadSessionResult = inTransaction {
        val resource = findOrCreateResource(
            url = command.uploadUrl,
            resourceType = "IMAGE",
            ownerType = "USER",
            ownerId = command.ownerUserId,
            visibility = "PUBLIC",
            fileName = command.fileName,
            contentType = command.contentType,
            sizeBytes = command.sizeBytes,
            sha256 = command.sha256,
            createdBy = command.userId,
        )
        uploadSessionsMapper.insert(
            ResourceUploadSessions(
                id = command.uploadSessionId,
                resourceId = requireNotNull(resource.id),
                userId = command.userId,
                resourceType = "IMAGE",
                ownerType = "USER",
                ownerId = command.ownerUserId,
                purpose = "upload_profile_background",
                url = command.uploadUrl,
                fileName = command.fileName,
                contentType = command.contentType,
                sizeBytes = command.sizeBytes,
                sha256 = command.sha256,
                writeTokenExpiresAt = command.writeTokenExpiresAt,
                expiresAt = command.expiresAt,
            )
        )
        CreateUploadSessionResult.Created(UploadSessionCreatedResult(command.uploadSessionId, requireNotNull(resource.id), "USER", command.ownerUserId, command.uploadUrl))
    }

    fun completeUploadSession(command: CompleteUploadSessionCommand): CompleteUploadSessionResult = inTransactionWithStatus { tx ->
        val session = uploadSessionsMapper.findById(command.uploadSessionId)
            ?: return@inTransactionWithStatus CompleteUploadSessionResult.NotFound
        if (session.status != "CREATED") {
            return@inTransactionWithStatus CompleteUploadSessionResult.InvalidState
        }
        val resourceId = session.resourceId ?: return@inTransactionWithStatus CompleteUploadSessionResult.InvalidState
        val now = OffsetDateTime.now()
        if (!ensureUploadSessionAuthoringEditable(session, now, tx)) {
            return@inTransactionWithStatus CompleteUploadSessionResult.StatusInvalid
        }
        if (resourcesMapper.markReadyFromUpload(resourceId, command.contentType, command.sizeBytes, command.sha256) == 0) {
            tx.setRollbackOnly()
            return@inTransactionWithStatus CompleteUploadSessionResult.InvalidState
        }
        if (uploadSessionsMapper.markCompleted(session.id, now) == 0) {
            tx.setRollbackOnly()
            return@inTransactionWithStatus CompleteUploadSessionResult.InvalidState
        }
        when (session.purpose) {
            "upload_source_video" -> {
                if (videosMapper.markSourceUploaded(session.ownerId, session.url, now) == 0) {
                    tx.setRollbackOnly()
                    return@inTransactionWithStatus CompleteUploadSessionResult.InvalidState
                }
            }
            "upload_subtitle" -> {
                val language = subtitleLanguageFromUrl(session.url)
                    ?: run {
                        tx.setRollbackOnly()
                        return@inTransactionWithStatus CompleteUploadSessionResult.InvalidPurpose
                    }
                val updated = if (isVttSubtitle(session, command.contentType)) {
                    videoTracksMapper.markSubtitleVttUploadedReady(session.ownerId, language, session.url, now)
                } else {
                    videoTracksMapper.markSubtitleRawUploaded(session.ownerId, language, session.url, now)
                }
                if (updated == 0) {
                    tx.setRollbackOnly()
                    return@inTransactionWithStatus CompleteUploadSessionResult.InvalidState
                }
            }
            "upload_tutorial_source" -> {
                if (tutorialsMapper.updateSource(session.ownerId, session.url, null, now) == 0) {
                    tx.setRollbackOnly()
                    return@inTransactionWithStatus CompleteUploadSessionResult.InvalidState
                }
            }
            "upload_cover" -> {
                if (session.ownerType != "TUTORIAL" || tutorialsMapper.updateCover(session.ownerId, session.url, now) == 0) {
                    tx.setRollbackOnly()
                    return@inTransactionWithStatus CompleteUploadSessionResult.InvalidState
                }
            }
            "upload_avatar" -> {
                if (session.ownerType != "USER") {
                    tx.setRollbackOnly()
                    return@inTransactionWithStatus CompleteUploadSessionResult.InvalidState
                }
            }
            "upload_profile_background" -> {
                if (session.ownerType != "USER" || session.resourceType != "IMAGE") {
                    tx.setRollbackOnly()
                    return@inTransactionWithStatus CompleteUploadSessionResult.InvalidState
                }
            }
            else -> {
                tx.setRollbackOnly()
                return@inTransactionWithStatus CompleteUploadSessionResult.InvalidPurpose
            }
        }
        CompleteUploadSessionResult.Completed
    }

    fun cancelUploadSession(command: CancelUploadSessionCommand): CancelUploadSessionResult = inTransaction {
        val session = uploadSessionsMapper.findById(command.uploadSessionId)
            ?: return@inTransaction CancelUploadSessionResult.NotFound
        if (session.status != "CREATED") {
            return@inTransaction CancelUploadSessionResult.InvalidState
        }
        uploadSessionsMapper.markCanceled(command.uploadSessionId, OffsetDateTime.now())
        CancelUploadSessionResult.Canceled
    }

    fun deleteResource(command: DeleteResourceCommand): DeleteResourceResult = inTransaction {
        if (resourcesMapper.softDelete(command.resourceId) == 0) {
            DeleteResourceResult.NotFound
        } else {
            DeleteResourceResult.Deleted
        }
    }

    fun createComment(command: CreateCommentCommand): CreateCommentResult = inTransaction {
        val parent = command.parentId?.let { commentsMapper.findById(it) }
        if (command.parentId != null && (parent == null || parent.tutorialId != command.tutorialId || parent.status != "NORMAL" || parent.deletedAt != null)) {
            return@inTransaction CreateCommentResult.ParentInvalid
        }
        val comment = Comments(
            tutorialId = command.tutorialId,
            parentId = command.parentId,
            rootId = parent?.rootId ?: parent?.id,
            authorUserId = command.authorUserId,
            content = command.content,
            status = "NORMAL",
        )
        commentsMapper.insert(comment)
        CreateCommentResult.Created(requireNotNull(commentsMapper.findById(requireNotNull(comment.id))))
    }

    fun deleteComment(command: DeleteCommentCommand): DeleteCommentResult = inTransaction {
        val target = commentsMapper.findById(command.commentId)
            ?: return@inTransaction DeleteCommentResult.NotFound
        if (target.tutorialId != command.tutorialId || target.status != "NORMAL" || target.deletedAt != null) {
            return@inTransaction DeleteCommentResult.NotFound
        }
        if (!command.actorIsAdmin && target.authorUserId != command.actorUserId) {
            return@inTransaction DeleteCommentResult.Forbidden
        }
        val rootId = target.rootId ?: requireNotNull(target.id)
        val thread = commentsMapper.listThreadByRootId(command.tutorialId, rootId)
            .filter { it.status == "NORMAL" && it.deletedAt == null }
        val childrenByParentId = thread
            .filter { it.parentId != null }
            .groupBy { requireNotNull(it.parentId) }
        val targetId = requireNotNull(target.id)
        val deleteIds = mutableListOf<Long>()
        val queue = ArrayDeque<Long>()
        queue.add(targetId)
        while (queue.isNotEmpty()) {
            val currentId = queue.removeFirst()
            deleteIds += currentId
            childrenByParentId[currentId].orEmpty().forEach { child ->
                queue.add(requireNotNull(child.id))
            }
        }
        val deleted = commentsMapper.softDeleteByIds(deleteIds, OffsetDateTime.now())
        DeleteCommentResult.Deleted(deleted.toLong())
    }

    fun approveTutorialReview(command: ApproveTutorialReviewCommand): ApproveTutorialReviewResult = inTransaction {
        if (!command.actorIsAdmin) {
            return@inTransaction ApproveTutorialReviewResult.Forbidden
        }
        val tutorial = tutorialsMapper.findById(command.tutorialId)
            ?: return@inTransaction ApproveTutorialReviewResult.TutorialNotFound
        if (tutorial.deletedAt != null || tutorial.status == "DELETED") {
            return@inTransaction ApproveTutorialReviewResult.TutorialNotFound
        }
        if (tutorial.reviewStatus != "PENDING_REVIEW") {
            return@inTransaction ApproveTutorialReviewResult.InvalidReviewState
        }
        val videoId = tutorial.primaryVideoId
            ?: return@inTransaction ApproveTutorialReviewResult.PrimaryVideoNotFound
        val video = videosMapper.findById(videoId)
            ?: return@inTransaction ApproveTutorialReviewResult.PrimaryVideoNotFound
        if (video.status != "READY") {
            return@inTransaction ApproveTutorialReviewResult.InvalidVideoState
        }
        if (video.playbackUrl.isNullOrBlank()) {
            return@inTransaction ApproveTutorialReviewResult.PlaybackNotReady
        }
        if (video.durationMs == null) {
            return@inTransaction ApproveTutorialReviewResult.DurationNotReady
        }
        val sourceUrl = tutorial.sourceUrl
        if (sourceUrl.isNullOrBlank() || resourcesMapper.findByUrl(sourceUrl)?.status != "READY") {
            return@inTransaction ApproveTutorialReviewResult.SourceNotReady
        }
        val record = TutorialReviewRecords(
            tutorialId = command.tutorialId,
            communityId = tutorial.communityId,
            actorUserId = command.actorUserId,
            action = "APPROVE",
        )
        reviewRecordsMapper.insert(record)
        tutorialsMapper.approveReview(command.tutorialId, command.actorUserId)
        ApproveTutorialReviewResult.Approved(requireNotNull(record.id), videoId, video.status)
    }

    private fun findOrCreateResource(
        url: String,
        resourceType: String,
        ownerType: String,
        ownerId: Long,
        visibility: String,
        fileName: String?,
        contentType: String?,
        sizeBytes: Long?,
        sha256: String?,
        createdBy: Long,
    ): Resources {
        val resource = Resources(
            url = url,
            resourceType = resourceType,
            ownerType = ownerType,
            ownerId = ownerId,
            fileName = fileName,
            contentType = contentType,
            sizeBytes = sizeBytes,
            sha256 = sha256,
            visibility = visibility,
            status = "CREATED",
            createdBy = createdBy,
        )
        try {
            resourcesMapper.upsertCreatedUploadResource(resource)
        } catch (_: DuplicateKeyException) {
            // H2 MERGE can race on the unique url index; a concurrent session already created it.
        }
        return resourcesMapper.findByUrl(url)
            ?: throw IllegalStateException("resource upsert did not create or return url=$url")
    }

    private fun subtitleLanguageFromUrl(url: String): String? =
        url.substringAfterLast('/').substringBeforeLast('.', missingDelimiterValue = "").takeIf { it.isNotBlank() }

    private fun isVttSubtitle(session: ResourceUploadSessions, completedContentType: String?): Boolean {
        val contentTypes = listOfNotNull(completedContentType, session.contentType)
            .map { it.substringBefore(';').trim().lowercase() }
        return contentTypes.any { it in VTT_CONTENT_TYPES } ||
            session.url.endsWith(".vtt", ignoreCase = true) ||
            session.fileName?.endsWith(".vtt", ignoreCase = true) == true
    }

    private fun ensureUploadSessionAuthoringEditable(session: ResourceUploadSessions, now: OffsetDateTime, tx: TransactionStatus): Boolean =
        when (session.purpose) {
            "upload_source_video", "upload_subtitle" -> {
                val video = videosMapper.findById(session.ownerId) ?: return false
                val tutorial = video.tutorialId?.let { tutorialsMapper.findById(it) } ?: return false
                enterEditModeIfPublished(tutorial, now, tx)
            }
            "upload_tutorial_source", "upload_cover" -> {
                val tutorial = tutorialsMapper.findById(session.ownerId) ?: return false
                enterEditModeIfPublished(tutorial, now, tx)
            }
            else -> true
        }

    private fun enterEditModeIfPublished(tutorial: com.meow.content.entity.Tutorials, now: OffsetDateTime, tx: TransactionStatus): Boolean {
        if (!tutorial.canEnterAuthoringEditMode()) return false
        if (tutorial.status != "PUBLISHED" || tutorial.reviewStatus != "APPROVED") return true
        val updated = tutorialsMapper.markPublishedAsDraftForEdit(requireNotNull(tutorial.id), now)
        if (updated == 0) {
            tx.setRollbackOnly()
            return false
        }
        return true
    }

    private fun com.meow.content.entity.Tutorials.canEnterAuthoringEditMode(): Boolean =
        isAuthoringEditableDraft() || (status == "PUBLISHED" && reviewStatus == "APPROVED")

    private fun com.meow.content.entity.Tutorials.isAuthoringEditableDraft(): Boolean =
        status == "DRAFT" && reviewStatus in setOf("DRAFT", "REJECTED", "WITHDRAWN")

    private companion object {
        val VTT_CONTENT_TYPES = setOf("text/vtt", "text/x-vtt")
    }

    private fun <T> inTransaction(block: () -> T): T = template.execute { block() }
        ?: throw IllegalStateException("content transaction returned null")

    private fun <T> inTransactionWithStatus(block: (TransactionStatus) -> T): T = template.execute { status -> block(status) }
        ?: throw IllegalStateException("content transaction returned null")
}
