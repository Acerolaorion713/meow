package com.meow.media.orchestration

class MediaOutputUrlFactory {
    fun outputPrefixUrl(videoId: Long): String {
        requireValidVideoId(videoId)
        return "/file/public/videos/$videoId/"
    }

    fun playbackUrl(videoId: Long): String {
        requireValidVideoId(videoId)
        return "/file/public/videos/$videoId/hls/master.m3u8"
    }

    fun posterUrl(videoId: Long): String {
        requireValidVideoId(videoId)
        return "/file/public/videos/$videoId/poster/cover.jpg"
    }

    fun vttUrl(videoId: Long, language: String): String {
        requireValidVideoId(videoId)
        require(LANGUAGE_PATTERN.matches(language)) {
            "subtitle language must match ${LANGUAGE_PATTERN.pattern}"
        }
        return "/file/public/videos/$videoId/subtitles/$language.vtt"
    }

    private fun requireValidVideoId(videoId: Long) {
        require(videoId > 0) { "videoId must be positive" }
    }

    private companion object {
        val LANGUAGE_PATTERN = Regex("^[A-Za-z0-9_-]+$")
    }
}
