package com.meow.gateway.internal.tx

import com.meow.content.entity.MediaPipelines
import com.meow.content.entity.Resources
import com.meow.gateway.internal.mapper.content.MediaPipelinesMapper
import com.meow.gateway.internal.mapper.content.ResourcesMapper
import com.meow.gateway.internal.mapper.content.TutorialsMapper
import com.meow.gateway.internal.mapper.content.VideoTracksMapper
import com.meow.gateway.internal.mapper.content.VideosMapper
import com.meow.gateway.transaction.CompleteMediaPipelineCommand
import com.meow.gateway.transaction.CompleteMediaPipelineResult
import com.meow.gateway.transaction.CreateMediaPipelineCommand
import com.meow.gateway.transaction.CreateMediaPipelineResult
import com.meow.gateway.transaction.MarkMediaPipelineCanceledCommand
import com.meow.gateway.transaction.MarkMediaPipelineCanceledResult
import com.meow.gateway.transaction.MarkMediaPipelineFailedCommand
import com.meow.gateway.transaction.MarkMediaPipelineFailedResult
import com.meow.gateway.transaction.MarkMediaPipelineQueuedCommand
import com.meow.gateway.transaction.MarkMediaPipelineQueuedResult
import com.meow.gateway.transaction.MarkMediaPipelineRunningCommand
import com.meow.gateway.transaction.MarkMediaPipelineRunningResult
import com.meow.gateway.transaction.MarkMediaPipelineSucceededCommand
import com.meow.gateway.transaction.MarkMediaPipelineSucceededResult
import com.meow.gateway.transaction.MarkMediaTrackReadyCommand
import com.meow.gateway.transaction.MarkMediaTrackReadyResult
import com.meow.gateway.transaction.MarkMediaTracksProcessingCommand
import com.meow.gateway.transaction.MarkMediaTracksProcessingResult
import com.meow.gateway.transaction.MarkVideoMediaFailedCommand
import com.meow.gateway.transaction.MarkVideoMediaFailedResult
import com.meow.gateway.transaction.MarkVideoMediaProcessingCommand
import com.meow.gateway.transaction.MarkVideoMediaProcessingResult
import com.meow.gateway.transaction.MarkVideoMediaReadyCommand
import com.meow.gateway.transaction.MarkVideoMediaReadyResult
import com.meow.gateway.transaction.MarkVideoTracksFailedCommand
import com.meow.gateway.transaction.MarkVideoTracksFailedResult
import com.meow.gateway.transaction.UpsertMediaOutputResourceCommand
import com.meow.gateway.transaction.UpsertMediaOutputResourceResult
import java.time.OffsetDateTime
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.dao.DuplicateKeyException
import org.springframework.stereotype.Component
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.TransactionStatus
import org.springframework.transaction.support.TransactionTemplate

@Component
class MediaTxExecutor(
    @Qualifier("contentTransactionManager") transactionManager: PlatformTransactionManager,
    private val videosMapper: VideosMapper,
    private val videoTracksMapper: VideoTracksMapper,
    private val mediaPipelinesMapper: MediaPipelinesMapper,
    private val resourcesMapper: ResourcesMapper,
    private val tutorialsMapper: TutorialsMapper,
) {
    private val template = TransactionTemplate(transactionManager)

    fun createMediaPipeline(command: CreateMediaPipelineCommand): CreateMediaPipelineResult = inTransactionWithStatus { transactionStatus ->
        if (mediaPipelinesMapper.countByPipelineId(command.pipelineId) > 0) {
            return@inTransactionWithStatus CreateMediaPipelineResult.AlreadyExists
        }
        if (mediaPipelinesMapper.countActiveByVideoId(command.videoId) > 0) {
            return@inTransactionWithStatus CreateMediaPipelineResult.ActivePipelineExists
        }
        val video = videosMapper.findById(command.videoId)
            ?: return@inTransactionWithStatus CreateMediaPipelineResult.VideoNotFound
        if (video.status !in SUBMITTABLE_VIDEO_STATUSES) {
            return@inTransactionWithStatus CreateMediaPipelineResult.InvalidVideoState
        }
        if (video.tutorialId != command.tutorialId || video.sourceUrl != command.sourceUrl) {
            return@inTransactionWithStatus CreateMediaPipelineResult.InvalidVideoState
        }
        val tutorial = tutorialsMapper.findById(command.tutorialId)
            ?: return@inTransactionWithStatus CreateMediaPipelineResult.InvalidVideoState
        if (tutorial.status == "PUBLISHED" && tutorial.reviewStatus == "APPROVED") {
            if (tutorialsMapper.markPublishedAsDraftForEdit(command.tutorialId, now()) == 0) {
                transactionStatus.setRollbackOnly()
                return@inTransactionWithStatus CreateMediaPipelineResult.InvalidVideoState
            }
        }
        try {
            mediaPipelinesMapper.insert(
                MediaPipelines(
                    pipelineId = command.pipelineId,
                    tutorialId = command.tutorialId,
                    videoId = command.videoId,
                    sourceUrl = command.sourceUrl,
                    outputPrefixUrl = command.outputPrefixUrl,
                    status = STATUS_CREATED,
                    submittedBy = command.submittedBy,
                    reviewRecordId = command.reviewRecordId,
                )
            )
        } catch (ex: DuplicateKeyException) {
            transactionStatus.setRollbackOnly()
            return@inTransactionWithStatus classifyCreatePipelineConflict(ex)
        } catch (ex: DataIntegrityViolationException) {
            transactionStatus.setRollbackOnly()
            return@inTransactionWithStatus classifyCreatePipelineConflict(ex)
        }
        CreateMediaPipelineResult.Created
    }

    fun markMediaPipelineQueued(command: MarkMediaPipelineQueuedCommand): MarkMediaPipelineQueuedResult = inTransaction {
        val pipeline = mediaPipelinesMapper.findByPipelineId(command.pipelineId)
            ?: return@inTransaction MarkMediaPipelineQueuedResult.NotFound
        if (pipeline.status !in setOf(STATUS_CREATED, STATUS_QUEUED)) {
            return@inTransaction MarkMediaPipelineQueuedResult.InvalidState
        }
        mediaPipelinesMapper.markQueued(command.pipelineId, now())
        MarkMediaPipelineQueuedResult.Succeeded
    }

    fun markMediaPipelineRunning(command: MarkMediaPipelineRunningCommand): MarkMediaPipelineRunningResult = inTransaction {
        val pipeline = mediaPipelinesMapper.findByPipelineId(command.pipelineId)
            ?: return@inTransaction MarkMediaPipelineRunningResult.NotFound
        if (pipeline.status !in setOf(STATUS_CREATED, STATUS_QUEUED, STATUS_RUNNING)) {
            return@inTransaction MarkMediaPipelineRunningResult.InvalidState
        }
        mediaPipelinesMapper.markRunning(command.pipelineId, now())
        MarkMediaPipelineRunningResult.Succeeded
    }

    fun markMediaPipelineSucceeded(command: MarkMediaPipelineSucceededCommand): MarkMediaPipelineSucceededResult = inTransaction {
        val pipeline = mediaPipelinesMapper.findByPipelineId(command.pipelineId)
            ?: return@inTransaction MarkMediaPipelineSucceededResult.NotFound
        if (pipeline.status !in setOf(STATUS_QUEUED, STATUS_RUNNING, STATUS_SUCCEEDED)) {
            return@inTransaction MarkMediaPipelineSucceededResult.InvalidState
        }
        mediaPipelinesMapper.markSucceeded(command.pipelineId, now())
        MarkMediaPipelineSucceededResult.Succeeded
    }

    fun markMediaPipelineFailed(command: MarkMediaPipelineFailedCommand): MarkMediaPipelineFailedResult = inTransaction {
        val pipeline = mediaPipelinesMapper.findByPipelineId(command.pipelineId)
            ?: return@inTransaction MarkMediaPipelineFailedResult.NotFound
        if (pipeline.status !in setOf(STATUS_CREATED, STATUS_QUEUED, STATUS_RUNNING, STATUS_FAILED)) {
            return@inTransaction MarkMediaPipelineFailedResult.InvalidState
        }
        mediaPipelinesMapper.markFailed(command.pipelineId, command.reason, now())
        MarkMediaPipelineFailedResult.Succeeded
    }

    fun markMediaPipelineCanceled(command: MarkMediaPipelineCanceledCommand): MarkMediaPipelineCanceledResult = inTransaction {
        val pipeline = mediaPipelinesMapper.findByPipelineId(command.pipelineId)
            ?: return@inTransaction MarkMediaPipelineCanceledResult.NotFound
        if (pipeline.status !in setOf(STATUS_CREATED, STATUS_QUEUED, STATUS_RUNNING, STATUS_CANCELED)) {
            return@inTransaction MarkMediaPipelineCanceledResult.InvalidState
        }
        mediaPipelinesMapper.markCanceled(command.pipelineId, command.reason, now())
        MarkMediaPipelineCanceledResult.Succeeded
    }

    fun markVideoMediaProcessing(command: MarkVideoMediaProcessingCommand): MarkVideoMediaProcessingResult = inTransaction {
        val video = videosMapper.findById(command.videoId)
            ?: return@inTransaction MarkVideoMediaProcessingResult.VideoNotFound
        if (video.status !in setOf(STATUS_UPLOADED, STATUS_PROCESSING, STATUS_FAILED)) {
            return@inTransaction MarkVideoMediaProcessingResult.InvalidVideoState
        }
        val now = now()
        videosMapper.markProcessingIfUploadedFailedOrProcessing(command.videoId, now)
        MarkVideoMediaProcessingResult.Succeeded
    }

    fun markMediaTracksProcessing(command: MarkMediaTracksProcessingCommand): MarkMediaTracksProcessingResult = inTransaction {
        if (command.languages.isNotEmpty()) {
            videoTracksMapper.markProcessingByVideoIdAndLanguages(command.videoId, command.languages.distinct(), now())
        }
        MarkMediaTracksProcessingResult.Succeeded
    }

    fun markVideoMediaReady(command: MarkVideoMediaReadyCommand): MarkVideoMediaReadyResult = inTransaction {
        videosMapper.findById(command.videoId)
            ?: return@inTransaction MarkVideoMediaReadyResult.VideoNotFound
        if (command.durationMs <= 0) {
            return@inTransaction MarkVideoMediaReadyResult.InvalidDuration
        }
        videosMapper.markReady(command.videoId, command.playbackUrl, command.posterUrl, command.durationMs, command.width, command.height, now())
        MarkVideoMediaReadyResult.Succeeded
    }

    fun markVideoMediaFailed(command: MarkVideoMediaFailedCommand): MarkVideoMediaFailedResult = inTransaction {
        val video = videosMapper.findById(command.videoId)
            ?: return@inTransaction MarkVideoMediaFailedResult.VideoNotFound
        if (video.status !in setOf(STATUS_UPLOADED, STATUS_PROCESSING, STATUS_FAILED)) {
            return@inTransaction MarkVideoMediaFailedResult.InvalidVideoState
        }
        videosMapper.markFailed(command.videoId, command.reason, now())
        MarkVideoMediaFailedResult.Succeeded
    }

    fun markMediaTrackReady(command: MarkMediaTrackReadyCommand): MarkMediaTrackReadyResult = inTransaction {
        val updated = videoTracksMapper.markSubtitleReady(command.videoId, command.language, command.vttUrl, now())
        if (updated > 0) MarkMediaTrackReadyResult.Succeeded else MarkMediaTrackReadyResult.NotFoundOrInvalidState
    }

    fun markVideoTracksFailed(command: MarkVideoTracksFailedCommand): MarkVideoTracksFailedResult = inTransaction {
        videoTracksMapper.markFailedByVideoId(command.videoId, now())
        MarkVideoTracksFailedResult.Succeeded
    }

    fun completeMediaPipeline(command: CompleteMediaPipelineCommand): CompleteMediaPipelineResult = inTransactionWithStatus { transactionStatus ->
        if (command.durationMs <= 0) {
            return@inTransactionWithStatus CompleteMediaPipelineResult.InvalidPipelineState
        }
        val pipeline = mediaPipelinesMapper.findByPipelineId(command.pipelineId)
            ?: return@inTransactionWithStatus CompleteMediaPipelineResult.PipelineNotFound
        val video = videosMapper.findById(command.videoId)
            ?: return@inTransactionWithStatus CompleteMediaPipelineResult.VideoNotFound
        if (pipeline.videoId != command.videoId || pipeline.sourceUrl != video.sourceUrl) {
            return@inTransactionWithStatus CompleteMediaPipelineResult.InvalidPipelineState
        }
        if (pipeline.status !in setOf(STATUS_QUEUED, STATUS_RUNNING, STATUS_SUCCEEDED)) {
            return@inTransactionWithStatus CompleteMediaPipelineResult.InvalidPipelineState
        }
        val expectedPrefix = expectedOutputPrefixUrl(command.videoId)
        if (pipeline.outputPrefixUrl != expectedPrefix ||
            !isUnderPrefix(command.playbackUrl, pipeline.outputPrefixUrl) ||
            command.posterUrl?.takeIf { it.isNotBlank() }?.let { !isUnderPrefix(it, pipeline.outputPrefixUrl) } == true ||
            command.tracks.any { !isUnderPrefix(it.vttUrl, pipeline.outputPrefixUrl) } ||
            command.outputResources.any { !isUnderPrefix(it.url, pipeline.outputPrefixUrl) }
        ) {
            return@inTransactionWithStatus CompleteMediaPipelineResult.InvalidPipelineState
        }
        val requiredResourceUrls = buildSet {
            add(command.playbackUrl)
            command.posterUrl?.takeIf { it.isNotBlank() }?.let { add(it) }
            command.tracks.forEach { add(it.vttUrl) }
        }
        val outputResourceUrls = command.outputResources.map { it.url }.toSet()
        if (!outputResourceUrls.containsAll(requiredResourceUrls)) {
            return@inTransactionWithStatus CompleteMediaPipelineResult.InvalidPipelineState
        }
        if (command.tracks.isNotEmpty()) {
            val languages = command.tracks.map { it.language }
            val distinctLanguages = languages.distinct()
            if (distinctLanguages.size != languages.size ||
            videoTracksMapper.countReadyableSubtitleTracks(command.videoId, distinctLanguages) != distinctLanguages.size
            ) {
                return@inTransactionWithStatus CompleteMediaPipelineResult.InvalidPipelineState
            }
        }
        val now = now()
        val markedSucceeded = mediaPipelinesMapper.markSucceeded(command.pipelineId, now)
        if (markedSucceeded <= 0) {
            transactionStatus.setRollbackOnly()
            return@inTransactionWithStatus CompleteMediaPipelineResult.InvalidPipelineState
        }
        command.outputResources.forEach { upsertResource(it.toEntity()) }
        val posterUrl = command.posterUrl?.takeIf { it.isNotBlank() }
        videosMapper.markReady(command.videoId, command.playbackUrl, posterUrl, command.durationMs, command.width, command.height, now)
        if (posterUrl != null) {
            tutorialsMapper.updateCoverIfEmpty(pipeline.tutorialId, posterUrl, now)
        }
        tutorialsMapper.publishIfApprovedPrimaryReady(pipeline.tutorialId, command.videoId, now)
        command.tracks.forEach { track ->
            val updated = videoTracksMapper.markSubtitleReady(command.videoId, track.language, track.vttUrl, now)
            if (updated <= 0) {
                transactionStatus.setRollbackOnly()
                return@inTransactionWithStatus CompleteMediaPipelineResult.InvalidPipelineState
            }
        }
        CompleteMediaPipelineResult.Succeeded
    }

    fun upsertMediaOutputResource(command: UpsertMediaOutputResourceCommand): UpsertMediaOutputResourceResult = inTransaction {
        upsertResource(command.toEntity())
        UpsertMediaOutputResourceResult.Succeeded
    }

    private fun upsertResource(entity: Resources) {
        resourcesMapper.upsertReadyMediaOutputResource(entity)
    }

    private fun UpsertMediaOutputResourceCommand.toEntity() = Resources(
        url = url,
        resourceType = resourceType,
        ownerType = ownerType,
        ownerId = ownerId,
        contentType = contentType,
        visibility = visibility,
        status = status,
        createdBy = createdBy,
    )

    private fun now(): OffsetDateTime = OffsetDateTime.now()

    private fun expectedOutputPrefixUrl(videoId: Long): String = "/file/public/videos/$videoId/"

    private fun isUnderPrefix(url: String, prefix: String): Boolean = url.startsWith(prefix)

    private companion object {
        const val STATUS_CREATED = "CREATED"
        const val STATUS_QUEUED = "QUEUED"
        const val STATUS_RUNNING = "RUNNING"
        const val STATUS_SUCCEEDED = "SUCCEEDED"
        const val STATUS_FAILED = "FAILED"
        const val STATUS_CANCELED = "CANCELED"
        const val STATUS_UPLOADED = "UPLOADED"
        const val STATUS_PROCESSING = "PROCESSING"

        val SUBMITTABLE_VIDEO_STATUSES = setOf(STATUS_UPLOADED, STATUS_FAILED)
    }

    private fun classifyCreatePipelineConflict(ex: DataIntegrityViolationException): CreateMediaPipelineResult {
        val messages = mutableListOf<String>()
        var current: Throwable? = ex
        while (current != null) {
            current.message?.let(messages::add)
            current = current.cause
        }
        val text = messages.joinToString(" ").lowercase()
        return when {
            "uk_media_pipelines_video_active" in text -> CreateMediaPipelineResult.ActivePipelineExists
            "pipeline_id" in text -> CreateMediaPipelineResult.AlreadyExists
            else -> throw ex
        }
    }

    private fun <T> inTransaction(block: () -> T): T = template.execute { block() }
        ?: throw IllegalStateException("content transaction returned null")

    private fun <T> inTransactionWithStatus(block: (TransactionStatus) -> T): T = template.execute { status -> block(status) }
        ?: throw IllegalStateException("content transaction returned null")

}
