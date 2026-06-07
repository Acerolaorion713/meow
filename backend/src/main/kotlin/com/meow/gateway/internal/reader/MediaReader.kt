package com.meow.gateway.internal.reader

import com.meow.content.entity.MediaPipelines
import com.meow.content.entity.VideoTracks
import com.meow.content.entity.Videos
import com.meow.gateway.internal.mapper.content.MediaPipelinesMapper
import com.meow.gateway.internal.mapper.content.VideoTracksMapper
import com.meow.gateway.internal.mapper.content.VideosMapper
import com.meow.gateway.query.FindMediaPipelineQuery
import com.meow.gateway.query.FindLatestMediaPipelineByVideoQuery
import com.meow.gateway.query.FindMediaVideoQuery
import com.meow.gateway.query.ListActiveMediaPipelinesQuery
import com.meow.gateway.query.ListMediaTracksQuery
import com.meow.gateway.query.MediaPipelineSnapshot
import com.meow.gateway.query.MediaTrackSnapshot
import com.meow.gateway.query.MediaVideoSnapshot
import org.springframework.stereotype.Component

@Component
class MediaReader(
    private val videosMapper: VideosMapper,
    private val videoTracksMapper: VideoTracksMapper,
    private val mediaPipelinesMapper: MediaPipelinesMapper,
) {
    fun findMediaVideo(query: FindMediaVideoQuery): MediaVideoSnapshot? =
        videosMapper.findById(query.videoId)?.toSnapshot()

    fun listMediaTracks(query: ListMediaTracksQuery): List<MediaTrackSnapshot> =
        videoTracksMapper.listByVideoId(query.videoId).map { it.toSnapshot() }

    fun findMediaPipeline(query: FindMediaPipelineQuery): MediaPipelineSnapshot? =
        mediaPipelinesMapper.findByPipelineId(query.pipelineId)?.toSnapshot()

    fun findLatestMediaPipelineByVideo(query: FindLatestMediaPipelineByVideoQuery): MediaPipelineSnapshot? =
        mediaPipelinesMapper.findLatestByVideoId(query.videoId)?.toSnapshot()

    fun listActiveMediaPipelines(query: ListActiveMediaPipelinesQuery): List<MediaPipelineSnapshot> {
        val limit = query.limit.coerceIn(1, 200)
        return mediaPipelinesMapper.listActive(limit).map { it.toSnapshot() }
    }

    private fun Videos.toSnapshot() = MediaVideoSnapshot(
        videoId = requireNotNull(id) { "video id is null" },
        tutorialId = tutorialId,
        sourceUrl = sourceUrl.orEmpty(),
        playbackUrl = playbackUrl,
        posterUrl = posterUrl,
        playbackType = playbackType,
        durationMs = durationMs,
        width = width,
        height = height,
        status = status,
    )

    private fun VideoTracks.toSnapshot() = MediaTrackSnapshot(
        id = id,
        videoId = videoId,
        language = language,
        kind = kind,
        rawUrl = rawUrl,
        vttUrl = vttUrl,
        status = status,
        format = rawUrl?.substringAfterLast('.', missingDelimiterValue = "")?.lowercase().orEmpty(),
    )

    private fun MediaPipelines.toSnapshot() = MediaPipelineSnapshot(
        pipelineId = pipelineId,
        videoId = videoId,
        tutorialId = tutorialId,
        sourceUrl = sourceUrl,
        outputPrefixUrl = outputPrefixUrl,
        status = status,
        submittedBy = submittedBy,
        reviewRecordId = reviewRecordId,
        errorMessage = errorMessage,
    )
}
