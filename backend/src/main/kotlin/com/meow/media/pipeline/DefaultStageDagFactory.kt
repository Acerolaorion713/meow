package com.meow.media.pipeline

import com.meow.media.client.dto.MediaStagePlan
import com.meow.media.client.dto.MediaSubtitleInput

class DefaultStageDagFactory {
    fun build(pipelineId: String, subtitles: List<MediaSubtitleInput> = emptyList()): List<MediaStagePlan> {
        require(pipelineId.isNotBlank()) { "pipelineId must not be blank" }

        val prepare = stageId(pipelineId, PREPARE_WORKSPACE)
        val probe = stageId(pipelineId, PROBE_SOURCE)
        val transcode = stageId(pipelineId, TRANSCODE_HLS_720P)
        val cover = stageId(pipelineId, EXTRACT_DEFAULT_COVER)
        val frames = stageId(pipelineId, EXTRACT_TIMELINE_FRAMES)
        val verify = stageId(pipelineId, VERIFY_MEDIA_OUTPUTS)
        val publish = stageId(pipelineId, PUBLISH_OUTPUTS)

        val parseSubtitleStages = subtitles.map { subtitle ->
            val language = sanitizeStageToken(subtitle.language)
            MediaStagePlan(
                stageId = stageId(pipelineId, "$PARSE_SUBTITLE-$language"),
                stageType = PARSE_SUBTITLE,
                dependsOn = listOf(prepare),
                config = mapOf("subtitle_language" to subtitle.language),
            )
        }

        return buildList {
            add(MediaStagePlan(stageId = prepare, stageType = PREPARE_WORKSPACE))
            add(MediaStagePlan(stageId = probe, stageType = PROBE_SOURCE, dependsOn = listOf(prepare)))
            add(MediaStagePlan(stageId = transcode, stageType = TRANSCODE_HLS_720P, dependsOn = listOf(probe)))
            add(MediaStagePlan(stageId = cover, stageType = EXTRACT_DEFAULT_COVER, dependsOn = listOf(probe)))
            add(MediaStagePlan(stageId = frames, stageType = EXTRACT_TIMELINE_FRAMES, dependsOn = listOf(probe)))
            addAll(parseSubtitleStages)
            add(
                MediaStagePlan(
                    stageId = verify,
                    stageType = VERIFY_MEDIA_OUTPUTS,
                    dependsOn = listOf(transcode, cover, frames) + parseSubtitleStages.map { it.stageId },
                )
            )
            add(MediaStagePlan(stageId = publish, stageType = PUBLISH_OUTPUTS, dependsOn = listOf(verify)))
        }
    }

    private fun stageId(pipelineId: String, suffix: String): String = "$pipelineId-$suffix"

    private fun sanitizeStageToken(value: String): String {
        return value.trim().replace(Regex("[^A-Za-z0-9_-]"), "-")
    }

    companion object {
        const val PREPARE_WORKSPACE = "prepare_workspace"
        const val PROBE_SOURCE = "probe_source"
        const val TRANSCODE_HLS_720P = "transcode_hls_720p"
        const val EXTRACT_DEFAULT_COVER = "extract_default_cover"
        const val EXTRACT_TIMELINE_FRAMES = "extract_timeline_frames"
        const val PARSE_SUBTITLE = "parse_subtitle"
        const val VERIFY_MEDIA_OUTPUTS = "verify_media_outputs"
        const val PUBLISH_OUTPUTS = "publish_outputs"
    }
}
