package com.meow.media.orchestration.adapter

import com.meow.gateway.DataGateway
import com.meow.gateway.query.ListMediaTracksQuery
import com.meow.gateway.query.listMediaTracks
import com.meow.gateway.transaction.MarkMediaTrackReadyCommand
import com.meow.gateway.transaction.MarkMediaTrackReadyResult
import com.meow.gateway.transaction.MarkVideoMediaProcessingCommand
import com.meow.gateway.transaction.MarkVideoMediaProcessingResult
import com.meow.gateway.transaction.MarkVideoTracksFailedCommand
import com.meow.gateway.transaction.markMediaTrackReady
import com.meow.gateway.transaction.markVideoMediaProcessing
import com.meow.gateway.transaction.markVideoTracksFailed
import com.meow.media.orchestration.dto.MediaTrackSnapshot
import com.meow.media.orchestration.port.MediaTrackPort

class DataGatewayMediaTrackPort(
    private val dataGateway: DataGateway,
) : MediaTrackPort {
    override fun findByVideoId(videoId: Long): List<MediaTrackSnapshot> =
        dataGateway.query.listMediaTracks(ListMediaTracksQuery(videoId)).map {
            MediaTrackSnapshot(
                id = it.id,
                videoId = it.videoId,
                language = it.language,
                rawUrl = it.rawUrl.orEmpty(),
                vttUrl = it.vttUrl,
                status = it.status,
                format = it.format,
            )
        }

    override fun markProcessing(videoId: Long, languages: List<String>) {
        when (val result = dataGateway.transaction.markVideoMediaProcessing(MarkVideoMediaProcessingCommand(videoId, pipelineId = "", languages = languages))) {
            MarkVideoMediaProcessingResult.Succeeded -> Unit
            else -> error("Cannot mark tracks for video $videoId processing: $result")
        }
    }

    override fun markReady(videoId: Long, language: String, vttUrl: String) {
        when (val result = dataGateway.transaction.markMediaTrackReady(MarkMediaTrackReadyCommand(videoId, language, vttUrl))) {
            MarkMediaTrackReadyResult.Succeeded -> Unit
            else -> error("Cannot mark track $language for video $videoId ready: $result")
        }
    }

    override fun markFailed(videoId: Long, reason: String?) {
        dataGateway.transaction.markVideoTracksFailed(MarkVideoTracksFailedCommand(videoId, reason))
    }
}
