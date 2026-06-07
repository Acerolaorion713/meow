package com.meow.media.orchestration.adapter

import com.meow.gateway.DataGateway
import com.meow.gateway.query.FindMediaVideoQuery
import com.meow.gateway.query.findMediaVideo
import com.meow.gateway.transaction.MarkVideoMediaFailedCommand
import com.meow.gateway.transaction.MarkVideoMediaFailedResult
import com.meow.gateway.transaction.MarkVideoMediaProcessingCommand
import com.meow.gateway.transaction.MarkVideoMediaProcessingResult
import com.meow.gateway.transaction.MarkVideoMediaReadyCommand
import com.meow.gateway.transaction.MarkVideoMediaReadyResult
import com.meow.gateway.transaction.markVideoMediaFailed
import com.meow.gateway.transaction.markVideoMediaProcessing
import com.meow.gateway.transaction.markVideoMediaReady
import com.meow.media.orchestration.dto.MediaVideoSnapshot
import com.meow.media.orchestration.port.MediaVideoPort

class DataGatewayMediaVideoPort(
    private val dataGateway: DataGateway,
) : MediaVideoPort {
    override fun findById(videoId: Long): MediaVideoSnapshot? =
        dataGateway.query.findMediaVideo(FindMediaVideoQuery(videoId))?.let {
            MediaVideoSnapshot(
                videoId = it.videoId,
                tutorialId = it.tutorialId,
                sourceUrl = it.sourceUrl,
                playbackUrl = it.playbackUrl,
                posterUrl = it.posterUrl,
                playbackType = it.playbackType,
                durationMs = it.durationMs,
                width = it.width,
                height = it.height,
                status = it.status,
            )
        }

    override fun markProcessing(videoId: Long, pipelineId: String) {
        when (val result = dataGateway.transaction.markVideoMediaProcessing(MarkVideoMediaProcessingCommand(videoId, pipelineId, emptyList()))) {
            MarkVideoMediaProcessingResult.Succeeded -> Unit
            else -> error("Cannot mark video $videoId processing: $result")
        }
    }

    override fun markReady(videoId: Long, playbackUrl: String, posterUrl: String?, durationMs: Long, width: Int?, height: Int?) {
        when (val result = dataGateway.transaction.markVideoMediaReady(MarkVideoMediaReadyCommand(videoId, playbackUrl, posterUrl, durationMs, width, height))) {
            MarkVideoMediaReadyResult.Succeeded -> Unit
            else -> error("Cannot mark video $videoId ready: $result")
        }
    }

    override fun markFailed(videoId: Long, reason: String?) {
        when (val result = dataGateway.transaction.markVideoMediaFailed(MarkVideoMediaFailedCommand(videoId, reason))) {
            MarkVideoMediaFailedResult.Succeeded -> Unit
            else -> error("Cannot mark video $videoId failed: $result")
        }
    }

    override fun keepUploaded(videoId: Long) = Unit
}
