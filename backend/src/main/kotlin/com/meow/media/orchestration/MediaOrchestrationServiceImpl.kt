package com.meow.media.orchestration

import com.meow.media.client.MediaClient
import com.meow.media.client.dto.CancelMediaPipelineResult
import com.meow.media.client.exception.MediaClientException
import com.meow.media.orchestration.dto.MediaPipelineCreateCommand
import com.meow.media.orchestration.dto.MediaPipelineSubmissionResult
import com.meow.media.orchestration.dto.MediaPipelineSyncResult
import com.meow.media.orchestration.dto.MediaTrackSnapshot
import com.meow.media.orchestration.dto.MediaVideoSnapshot
import com.meow.media.orchestration.dto.UpsertMediaResourceCommand
import com.meow.media.orchestration.port.CompleteMediaPipelinePortCommand
import com.meow.media.orchestration.port.CompleteMediaTrackPortOutput
import com.meow.media.orchestration.port.MediaPipelineCompletionPort
import com.meow.media.orchestration.port.MediaPipelinePort
import com.meow.media.orchestration.port.MediaTrackPort
import com.meow.media.orchestration.port.MediaVideoPort
import com.meow.media.pipeline.MediaPipelineBuildInput
import com.meow.media.pipeline.MediaPipelinePlanBuilder
import com.meow.media.pipeline.MediaPipelineStatus
import com.meow.media.pipeline.MediaStatusTranslator
import com.meow.media.pipeline.MediaSubtitleInput

class MediaOrchestrationServiceImpl(
    private val videoPort: MediaVideoPort,
    private val trackPort: MediaTrackPort,
    private val pipelinePort: MediaPipelinePort,
    private val completionPort: MediaPipelineCompletionPort,
    private val mediaClient: MediaClient,
    private val planBuilder: MediaPipelinePlanBuilder = MediaPipelinePlanBuilder(),
    private val outputUrlFactory: MediaOutputUrlFactory = MediaOutputUrlFactory(),
    private val outputRegistrar: MediaOutputRegistrar,
) : MediaOrchestrationService {

    override fun submitForVideo(
        videoId: Long,
        submittedBy: Long,
        reviewRecordId: Long?,
    ): MediaPipelineSubmissionResult {
        val video = requireVideo(videoId)
        require(video.status in SUBMITTABLE_VIDEO_STATUSES) {
            "Video $videoId must be UPLOADED or FAILED before media submission: current=${video.status}"
        }
        require(video.sourceUrl.isNotBlank()) { "Video $videoId sourceUrl must not be blank" }

        val tracks = uploadedSubtitleInputs(videoId)
        val outputPrefixUrl = outputUrlFactory.outputPrefixUrl(videoId)
        val command = planBuilder.build(
            MediaPipelineBuildInput(
                videoId = videoId,
                sourceUrl = video.sourceUrl,
                outputPrefixUrl = outputPrefixUrl,
                subtitles = tracks.map { track ->
                    MediaSubtitleInput(
                        language = track.language,
                        rawUrl = track.rawUrl,
                        format = track.format,
                    )
                },
            )
        )

        pipelinePort.create(
            MediaPipelineCreateCommand(
                pipelineId = command.pipelineId,
                videoId = videoId,
                tutorialId = video.tutorialId,
                sourceUrl = video.sourceUrl,
                outputPrefixUrl = outputPrefixUrl,
                submittedBy = submittedBy,
                reviewRecordId = reviewRecordId,
            )
        )

        val result = try {
            mediaClient.submitPipeline(command)
        } catch (ex: Exception) {
            pipelinePort.markFailed(command.pipelineId, ex.message)
            videoPort.keepUploaded(videoId)
            throw ex
        }

        pipelinePort.markQueued(command.pipelineId)
        videoPort.markProcessing(videoId, command.pipelineId)
        trackPort.markProcessing(videoId, tracks.map { it.language })
        return MediaPipelineSubmissionResult(
            pipelineId = command.pipelineId,
            videoId = videoId,
            status = MediaStatusTranslator.toMediaPipelineDbStatus(result.status),
        )
    }

    override fun syncPipeline(pipelineId: String): MediaPipelineSyncResult {
        val pipeline = pipelinePort.findByPipelineId(pipelineId)
            ?: throw MediaClientException("Media pipeline not found: $pipelineId")
        val status = mediaClient.getPipelineStatus(pipelineId)

        return when (status.status) {
            MediaPipelineStatus.QUEUED -> {
                pipelinePort.markQueued(pipelineId)
                MediaPipelineSyncResult(pipelineId, STATUS_QUEUED, videoStatus = null)
            }
            MediaPipelineStatus.RUNNING,
            MediaPipelineStatus.CANCELING,
            -> {
                pipelinePort.markRunning(pipelineId)
                MediaPipelineSyncResult(pipelineId, STATUS_RUNNING, videoStatus = null)
            }
            MediaPipelineStatus.SUCCEEDED -> {
                val durationMs = status.durationMs
                if (durationMs == null || durationMs <= 0) {
                    val reason = "media pipeline succeeded but durationMs missing or invalid"
                    pipelinePort.markFailed(pipelineId, reason)
                    videoPort.markFailed(pipeline.videoId, reason)
                    trackPort.markFailed(pipeline.videoId, reason)
                    return MediaPipelineSyncResult(pipelineId, STATUS_FAILED, videoStatus = STATUS_FAILED)
                }
                val video = requireVideo(pipeline.videoId)
                val tracks = outputTracks(pipeline.videoId)
                completeSucceededPipeline(
                    pipelineId = pipelineId,
                    submittedBy = pipeline.submittedBy,
                    video = video,
                    tracks = tracks,
                    durationMs = durationMs,
                    width = status.width,
                    height = status.height,
                )
                MediaPipelineSyncResult(pipelineId, STATUS_SUCCEEDED, videoStatus = STATUS_READY)
            }
            MediaPipelineStatus.FAILED -> {
                val reason = status.errorMessage
                pipelinePort.markFailed(pipelineId, reason)
                videoPort.markFailed(pipeline.videoId, reason)
                trackPort.markFailed(pipeline.videoId, reason)
                MediaPipelineSyncResult(pipelineId, STATUS_FAILED, videoStatus = STATUS_FAILED)
            }
            MediaPipelineStatus.CANCELED -> {
                val reason = "canceled"
                pipelinePort.markCanceled(pipelineId, reason)
                videoPort.markFailed(pipeline.videoId, reason)
                trackPort.markFailed(pipeline.videoId, reason)
                MediaPipelineSyncResult(pipelineId, STATUS_CANCELED, videoStatus = STATUS_FAILED)
            }
            MediaPipelineStatus.CREATED -> {
                pipelinePort.markQueued(pipelineId)
                MediaPipelineSyncResult(pipelineId, STATUS_QUEUED, videoStatus = null)
            }
            MediaPipelineStatus.DISABLED,
            MediaPipelineStatus.UNKNOWN,
            -> throw MediaClientException("Cannot sync Media pipeline $pipelineId with status ${status.status}")
        }
    }

    override fun cancelPipeline(pipelineId: String): CancelMediaPipelineResult {
        val pipeline = pipelinePort.findByPipelineId(pipelineId)
            ?: throw MediaClientException("Media pipeline not found: $pipelineId")
        val result = mediaClient.cancelPipeline(pipelineId)
        if (result.accepted) {
            val reason = result.message ?: "canceled"
            pipelinePort.markCanceled(pipelineId, reason)
            videoPort.markFailed(pipeline.videoId, reason)
            trackPort.markFailed(pipeline.videoId, reason)
        }
        return result
    }

    private fun requireVideo(videoId: Long): MediaVideoSnapshot {
        return videoPort.findById(videoId)
            ?: throw MediaClientException("Video not found: $videoId")
    }

    private fun uploadedSubtitleInputs(videoId: Long): List<MediaTrackSnapshot> {
        return trackPort.findByVideoId(videoId)
            .filter { it.kind == KIND_SUBTITLE && it.status == STATUS_UPLOADED && it.rawUrl.isNotBlank() }
    }

    private fun outputTracks(videoId: Long): List<MediaTrackSnapshot> {
        return trackPort.findByVideoId(videoId)
            .filter { it.kind == KIND_SUBTITLE && it.rawUrl.isNotBlank() && it.status in OUTPUT_TRACK_STATUSES }
    }

    private fun completeSucceededPipeline(
        pipelineId: String,
        submittedBy: Long,
        video: MediaVideoSnapshot,
        tracks: List<MediaTrackSnapshot>,
        durationMs: Long,
        width: Int?,
        height: Int?,
    ) {
        tracks.forEach { track ->
            require(track.videoId == video.videoId) { "track.videoId must match video.videoId" }
        }
        val playbackUrl = outputUrlFactory.playbackUrl(video.videoId)
        val posterUrl = outputUrlFactory.posterUrl(video.videoId)
        val trackOutputs = tracks.map { track ->
            CompleteMediaTrackPortOutput(
                language = track.language,
                vttUrl = outputUrlFactory.vttUrl(video.videoId, track.language),
            )
        }
        completionPort.complete(
            CompleteMediaPipelinePortCommand(
                pipelineId = pipelineId,
                videoId = video.videoId,
                playbackUrl = playbackUrl,
                posterUrl = posterUrl,
                durationMs = durationMs,
                width = width,
                height = height,
                tracks = trackOutputs,
                outputResources = buildOutputResources(video.videoId, playbackUrl, posterUrl, trackOutputs, submittedBy),
            )
        )
    }

    private fun buildOutputResources(
        videoId: Long,
        playbackUrl: String,
        posterUrl: String,
        tracks: List<CompleteMediaTrackPortOutput>,
        createdBy: Long,
    ): List<UpsertMediaResourceCommand> {
        return buildList {
            add(
                UpsertMediaResourceCommand(
                    url = playbackUrl,
                    resourceType = MediaOutputRegistrar.RESOURCE_TYPE_HLS_PLAYLIST,
                    ownerId = videoId,
                    contentType = MediaOutputRegistrar.CONTENT_TYPE_HLS,
                    createdBy = createdBy,
                )
            )
            add(
                UpsertMediaResourceCommand(
                    url = posterUrl,
                    resourceType = MediaOutputRegistrar.RESOURCE_TYPE_IMAGE,
                    ownerId = videoId,
                    contentType = MediaOutputRegistrar.CONTENT_TYPE_JPEG,
                    createdBy = createdBy,
                )
            )
            tracks.forEach { track ->
                add(
                    UpsertMediaResourceCommand(
                        url = track.vttUrl,
                        resourceType = MediaOutputRegistrar.RESOURCE_TYPE_SUBTITLE,
                        ownerId = videoId,
                        contentType = MediaOutputRegistrar.CONTENT_TYPE_VTT,
                        createdBy = createdBy,
                    )
                )
            }
        }
    }

    private companion object {
        const val STATUS_CREATED = "CREATED"
        const val STATUS_QUEUED = "QUEUED"
        const val STATUS_RUNNING = "RUNNING"
        const val STATUS_SUCCEEDED = "SUCCEEDED"
        const val STATUS_FAILED = "FAILED"
        const val STATUS_CANCELED = "CANCELED"
        const val STATUS_READY = "READY"
        const val STATUS_UPLOADED = "UPLOADED"
        const val KIND_SUBTITLE = "SUBTITLE"

        val SUBMITTABLE_VIDEO_STATUSES = setOf(STATUS_UPLOADED, STATUS_FAILED)
        val OUTPUT_TRACK_STATUSES = setOf(STATUS_UPLOADED, "PROCESSING")
    }
}
