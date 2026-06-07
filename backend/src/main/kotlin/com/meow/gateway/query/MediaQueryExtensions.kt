package com.meow.gateway.query

data class FindMediaVideoQuery(
    val videoId: Long,
)

data class ListMediaTracksQuery(
    val videoId: Long,
)

data class ListActiveMediaPipelinesQuery(
    val limit: Int = 50,
)

data class FindMediaPipelineQuery(
    val pipelineId: String,
)

data class FindLatestMediaPipelineByVideoQuery(
    val videoId: Long,
)

data class MediaVideoSnapshot(
    val videoId: Long,
    val tutorialId: Long?,
    val sourceUrl: String,
    val playbackUrl: String?,
    val posterUrl: String?,
    val playbackType: String,
    val durationMs: Long?,
    val width: Int?,
    val height: Int?,
    val status: String,
)

data class MediaTrackSnapshot(
    val id: Long?,
    val videoId: Long,
    val language: String,
    val kind: String,
    val rawUrl: String?,
    val vttUrl: String?,
    val status: String,
    val format: String,
)

data class MediaPipelineSnapshot(
    val pipelineId: String,
    val videoId: Long,
    val tutorialId: Long?,
    val sourceUrl: String,
    val outputPrefixUrl: String,
    val status: String,
    val submittedBy: Long,
    val reviewRecordId: Long?,
    val errorMessage: String?,
)

fun DataQuery.findMediaVideo(query: FindMediaVideoQuery): MediaVideoSnapshot? =
    mediaReader.findMediaVideo(query)

fun DataQuery.listMediaTracks(query: ListMediaTracksQuery): List<MediaTrackSnapshot> =
    mediaReader.listMediaTracks(query)

fun DataQuery.findMediaPipeline(query: FindMediaPipelineQuery): MediaPipelineSnapshot? =
    mediaReader.findMediaPipeline(query)

fun DataQuery.findLatestMediaPipelineByVideo(query: FindLatestMediaPipelineByVideoQuery): MediaPipelineSnapshot? =
    mediaReader.findLatestMediaPipelineByVideo(query)

fun DataQuery.listActiveMediaPipelines(query: ListActiveMediaPipelinesQuery): List<MediaPipelineSnapshot> =
    mediaReader.listActiveMediaPipelines(query)
