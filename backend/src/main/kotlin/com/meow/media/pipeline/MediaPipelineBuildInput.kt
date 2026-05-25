package com.meow.media.pipeline

data class MediaPipelineBuildInput(
    val videoId: Long,
    val sourceUrl: String,
    val outputPrefixUrl: String? = null,
    val subtitles: List<MediaSubtitleInput> = emptyList(),
)

data class MediaSubtitleInput(
    val language: String,
    val rawUrl: String,
    val format: String,
)
