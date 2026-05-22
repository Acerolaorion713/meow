package com.meow.media.orchestration.port

import com.meow.media.orchestration.dto.MediaTrackSnapshot

interface MediaTrackPort {
    fun findUploadedTracks(videoId: Long): List<MediaTrackSnapshot>

    fun markProcessing(videoId: Long, languages: List<String>)

    fun markReady(videoId: Long, language: String, vttUrl: String)

    fun markFailed(videoId: Long, reason: String?)
}
