package com.meow.media.pipeline

import com.meow.media.client.dto.MediaObjectRef
import com.meow.media.client.dto.MediaOutputRef
import com.meow.media.client.dto.SubmitMediaPipelineCommand
import com.meow.media.client.dto.MediaSubtitleInput as MediaClientSubtitleInput

class MediaPipelinePlanBuilder(
    private val pipelineIdGenerator: PipelineIdGenerator = PipelineIdGenerator(),
    private val stageDagFactory: DefaultStageDagFactory = DefaultStageDagFactory(),
) {
    fun build(input: MediaPipelineBuildInput): SubmitMediaPipelineCommand {
        validate(input)
        val pipelineId = pipelineIdGenerator.generate(input.videoId)
        val sourceObject = FileObjectUrl.parse(input.sourceUrl)
        val outputObject = FileObjectUrl.parse(input.outputPrefixUrl ?: defaultOutputPrefixUrl(input.videoId))
        require(outputObject.key.endsWith("/")) { "outputPrefixUrl must resolve to a key ending with /" }
        require(outputObject.toPath() == defaultOutputPrefixUrl(input.videoId)) {
            "outputPrefixUrl must be ${defaultOutputPrefixUrl(input.videoId)}"
        }
        val subtitleInputs = input.subtitles.map { subtitle ->
            val rawObject = FileObjectUrl.parse(subtitle.rawUrl)
            MediaClientSubtitleInput(
                language = subtitle.language,
                bucket = rawObject.bucket,
                key = rawObject.key,
                format = subtitle.format,
            )
        }

        return SubmitMediaPipelineCommand(
            pipelineId = pipelineId,
            videoId = input.videoId,
            sourceObject = MediaObjectRef(
                bucket = sourceObject.bucket,
                key = sourceObject.key,
            ),
            outputObject = MediaOutputRef(
                bucket = outputObject.bucket,
                prefix = outputObject.key,
            ),
            subtitleInputs = subtitleInputs,
            stages = stageDagFactory.build(pipelineId, subtitleInputs),
        )
    }

    private fun validate(input: MediaPipelineBuildInput) {
        require(input.videoId > 0) { "videoId must be positive" }
        require(input.sourceUrl.isNotBlank()) { "sourceUrl must not be blank" }
        require(input.outputPrefixUrl?.isNotBlank() != false) { "outputPrefixUrl must not be blank" }

        input.subtitles.forEach { subtitle ->
            require(subtitle.language.isNotBlank()) { "subtitle language must not be blank" }
            require(subtitle.rawUrl.isNotBlank()) { "subtitle rawUrl must not be blank" }
            require(subtitle.format.isNotBlank()) { "subtitle format must not be blank" }
        }
    }

    private fun defaultOutputPrefixUrl(videoId: Long): String = "/file/public/videos/$videoId/"
}
