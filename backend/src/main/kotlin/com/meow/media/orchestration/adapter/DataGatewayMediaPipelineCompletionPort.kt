package com.meow.media.orchestration.adapter

import com.meow.gateway.DataGateway
import com.meow.gateway.transaction.CompleteMediaPipelineCommand
import com.meow.gateway.transaction.CompleteMediaPipelineResult
import com.meow.gateway.transaction.CompleteMediaTrackOutput
import com.meow.gateway.transaction.UpsertMediaOutputResourceCommand
import com.meow.gateway.transaction.completeMediaPipeline
import com.meow.media.client.exception.MediaClientException
import com.meow.media.orchestration.port.CompleteMediaPipelinePortCommand
import com.meow.media.orchestration.port.MediaPipelineCompletionPort
import com.meow.resource.service.StorageHeadClient

class DataGatewayMediaPipelineCompletionPort(
    private val dataGateway: DataGateway,
    private val storageHeadClient: StorageHeadClient,
) : MediaPipelineCompletionPort {
    override fun complete(command: CompleteMediaPipelinePortCommand) {
        val posterUrl = command.posterUrl
            ?: throw MediaClientException("Cannot complete media pipeline ${command.pipelineId} for video ${command.videoId}: posterUrl is null")
        val requiredUrls = buildSet {
            add(command.playbackUrl)
            add(posterUrl)
            command.tracks.forEach { add(it.vttUrl) }
        }
        val missing = requiredUrls.firstOrNull { storageHeadClient.head(it) == null }
        if (missing != null) {
            throw MediaClientException("Cannot complete media pipeline ${command.pipelineId} for video ${command.videoId}: output object is missing: $missing")
        }
        val result = dataGateway.transaction.completeMediaPipeline(
            CompleteMediaPipelineCommand(
                pipelineId = command.pipelineId,
                videoId = command.videoId,
                playbackUrl = command.playbackUrl,
                posterUrl = posterUrl,
                durationMs = command.durationMs,
                width = command.width,
                height = command.height,
                tracks = command.tracks.map { CompleteMediaTrackOutput(it.language, it.vttUrl) },
                outputResources = command.outputResources.map {
                    UpsertMediaOutputResourceCommand(
                        url = it.url,
                        resourceType = it.resourceType,
                        ownerType = it.ownerType,
                        ownerId = it.ownerId,
                        visibility = it.visibility,
                        status = it.status,
                        contentType = it.contentType,
                        createdBy = it.createdBy,
                    )
                },
            )
        )
        if (result != CompleteMediaPipelineResult.Succeeded) {
            throw MediaClientException(
                "Cannot complete media pipeline ${command.pipelineId} for video ${command.videoId}: $result"
            )
        }
    }
}
