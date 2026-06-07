package com.meow.media.orchestration

import com.meow.media.orchestration.dto.MediaTrackSnapshot
import com.meow.media.orchestration.dto.MediaVideoSnapshot
import com.meow.media.orchestration.dto.UpsertMediaResourceCommand
import com.meow.media.orchestration.port.MediaResourceRegistryPort
import com.meow.media.orchestration.port.MediaTrackPort
import com.meow.media.orchestration.port.MediaVideoPort

class MediaOutputRegistrar(
    private val videoPort: MediaVideoPort,
    private val trackPort: MediaTrackPort,
    private val resourceRegistryPort: MediaResourceRegistryPort,
    private val outputUrlFactory: MediaOutputUrlFactory = MediaOutputUrlFactory(),
) {
    fun registerSucceededOutputs(
        video: MediaVideoSnapshot,
        tracks: List<MediaTrackSnapshot>,
        createdBy: Long,
    ) {
        tracks.forEach { track ->
            require(track.videoId == video.videoId) { "track.videoId must match video.videoId" }
        }

        val playbackUrl = outputUrlFactory.playbackUrl(video.videoId)
        val posterUrl = outputUrlFactory.posterUrl(video.videoId)

        resourceRegistryPort.upsertReadyResource(
            UpsertMediaResourceCommand(
                url = playbackUrl,
                resourceType = RESOURCE_TYPE_HLS_PLAYLIST,
                ownerId = video.videoId,
                contentType = CONTENT_TYPE_HLS,
                createdBy = createdBy,
            )
        )
        resourceRegistryPort.upsertReadyResource(
            UpsertMediaResourceCommand(
                url = posterUrl,
                resourceType = RESOURCE_TYPE_IMAGE,
                ownerId = video.videoId,
                contentType = CONTENT_TYPE_JPEG,
                createdBy = createdBy,
            )
        )

        tracks.forEach { track ->
            val vttUrl = outputUrlFactory.vttUrl(video.videoId, track.language)
            resourceRegistryPort.upsertReadyResource(
                UpsertMediaResourceCommand(
                    url = vttUrl,
                    resourceType = RESOURCE_TYPE_SUBTITLE,
                    ownerId = video.videoId,
                    contentType = CONTENT_TYPE_VTT,
                    createdBy = createdBy,
                )
            )
            trackPort.markReady(video.videoId, track.language, vttUrl)
        }

        val durationMs = requireNotNull(video.durationMs) { "video.durationMs is required to mark media ready" }
        require(durationMs > 0) { "video.durationMs must be positive to mark media ready" }
        videoPort.markReady(video.videoId, playbackUrl, posterUrl, durationMs, video.width, video.height)
    }

    companion object {
        const val RESOURCE_TYPE_HLS_PLAYLIST = "HLS_PLAYLIST"
        const val RESOURCE_TYPE_IMAGE = "IMAGE"
        const val RESOURCE_TYPE_SUBTITLE = "SUBTITLE"

        const val CONTENT_TYPE_HLS = "application/vnd.apple.mpegurl"
        const val CONTENT_TYPE_JPEG = "image/jpeg"
        const val CONTENT_TYPE_VTT = "text/vtt"
    }
}
