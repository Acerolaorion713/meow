package com.meow.media.orchestration.adapter

import com.meow.gateway.DataGateway
import com.meow.gateway.query.FindMediaPipelineQuery
import com.meow.gateway.query.findMediaPipeline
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
import com.meow.gateway.transaction.createMediaPipeline
import com.meow.gateway.transaction.markMediaPipelineCanceled
import com.meow.gateway.transaction.markMediaPipelineFailed
import com.meow.gateway.transaction.markMediaPipelineQueued
import com.meow.gateway.transaction.markMediaPipelineRunning
import com.meow.gateway.transaction.markMediaPipelineSucceeded
import com.meow.media.orchestration.dto.MediaPipelineCreateCommand
import com.meow.media.orchestration.dto.MediaPipelineSnapshot
import com.meow.media.orchestration.port.MediaPipelinePort

class DataGatewayMediaPipelinePort(
    private val dataGateway: DataGateway,
) : MediaPipelinePort {
    override fun create(command: MediaPipelineCreateCommand) {
        val tutorialId = command.tutorialId
            ?: error("tutorialId is required to create media pipeline ${command.pipelineId}")
        when (val result = dataGateway.transaction.createMediaPipeline(
            CreateMediaPipelineCommand(
                pipelineId = command.pipelineId,
                tutorialId = tutorialId,
                videoId = command.videoId,
                sourceUrl = command.sourceUrl,
                outputPrefixUrl = command.outputPrefixUrl,
                submittedBy = command.submittedBy,
                reviewRecordId = command.reviewRecordId,
            )
        )) {
            CreateMediaPipelineResult.Created -> Unit
            CreateMediaPipelineResult.AlreadyExists -> error("Media pipeline already exists: ${command.pipelineId}")
            CreateMediaPipelineResult.ActivePipelineExists -> error("Active media pipeline already exists for video ${command.videoId}")
            else -> error("Cannot create media pipeline ${command.pipelineId}: $result")
        }
    }

    override fun markQueued(pipelineId: String) {
        when (val result = dataGateway.transaction.markMediaPipelineQueued(MarkMediaPipelineQueuedCommand(pipelineId))) {
            MarkMediaPipelineQueuedResult.Succeeded -> Unit
            else -> error("Cannot mark media pipeline $pipelineId queued: $result")
        }
    }

    override fun markRunning(pipelineId: String) {
        when (val result = dataGateway.transaction.markMediaPipelineRunning(MarkMediaPipelineRunningCommand(pipelineId))) {
            MarkMediaPipelineRunningResult.Succeeded -> Unit
            else -> error("Cannot mark media pipeline $pipelineId running: $result")
        }
    }

    override fun markSucceeded(pipelineId: String) {
        when (val result = dataGateway.transaction.markMediaPipelineSucceeded(MarkMediaPipelineSucceededCommand(pipelineId))) {
            MarkMediaPipelineSucceededResult.Succeeded -> Unit
            else -> error("Cannot mark media pipeline $pipelineId succeeded: $result")
        }
    }

    override fun markFailed(pipelineId: String, reason: String?) {
        when (val result = dataGateway.transaction.markMediaPipelineFailed(MarkMediaPipelineFailedCommand(pipelineId, reason))) {
            MarkMediaPipelineFailedResult.Succeeded -> Unit
            else -> error("Cannot mark media pipeline $pipelineId failed: $result")
        }
    }

    override fun markCanceled(pipelineId: String, reason: String?) {
        when (val result = dataGateway.transaction.markMediaPipelineCanceled(MarkMediaPipelineCanceledCommand(pipelineId, reason))) {
            MarkMediaPipelineCanceledResult.Succeeded -> Unit
            else -> error("Cannot mark media pipeline $pipelineId canceled: $result")
        }
    }

    override fun findByPipelineId(pipelineId: String): MediaPipelineSnapshot? =
        dataGateway.query.findMediaPipeline(FindMediaPipelineQuery(pipelineId))?.let {
            MediaPipelineSnapshot(
                pipelineId = it.pipelineId,
                videoId = it.videoId,
                tutorialId = it.tutorialId,
                sourceUrl = it.sourceUrl,
                outputPrefixUrl = it.outputPrefixUrl,
                status = it.status,
                submittedBy = it.submittedBy,
                reviewRecordId = it.reviewRecordId,
                errorMessage = it.errorMessage,
            )
        }
}
