package com.meow.media.orchestration.port

import com.meow.media.orchestration.dto.MediaVideoSnapshot

interface MediaVideoPort {
    fun findById(videoId: Long): MediaVideoSnapshot?

    fun markProcessing(videoId: Long, pipelineId: String)

    fun markReady(videoId: Long, playbackUrl: String, posterUrl: String?, durationMs: Long, width: Int?, height: Int?)

    fun markFailed(videoId: Long, reason: String?)

    fun keepUploaded(videoId: Long)
}
