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
        requireCanonicalSourceUrl(input.videoId, sourceObject)
        val outputObject = FileObjectUrl.parse(input.outputPrefixUrl ?: defaultOutputPrefixUrl(input.videoId))
        require(outputObject.key.endsWith("/")) { "outputPrefixUrl must resolve to a key ending with /" }
        require(outputObject.toPath() == defaultOutputPrefixUrl(input.videoId)) {
            "outputPrefixUrl must be canonical ${defaultOutputPrefixUrl(input.videoId)}; custom output bucket/prefix is not supported"
        }
        val subtitleInputs = input.subtitles.map { subtitle ->
            val rawObject = FileObjectUrl.parse(subtitle.rawUrl)
            requireCanonicalSubtitleUrl(input.videoId, subtitle, rawObject)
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
            require(SUBTITLE_LANGUAGE_PATTERN.matches(subtitle.language)) {
                "subtitle language must match ${SUBTITLE_LANGUAGE_PATTERN.pattern}"
            }
            require(subtitle.rawUrl.isNotBlank()) { "subtitle rawUrl must not be blank" }
            require(subtitle.format.isNotBlank()) { "subtitle format must not be blank" }
            require(SUBTITLE_FORMAT_PATTERN.matches(subtitle.format)) {
                "subtitle format must match ${SUBTITLE_FORMAT_PATTERN.pattern}"
            }
        }
    }

    private fun requireCanonicalSourceUrl(videoId: Long, sourceObject: FileObjectUrl) {
        require(sourceObject.bucket == PRIVATE_BUCKET) {
            "sourceUrl must use private bucket: /file/private/videos/$videoId/raw/source.{ext}"
        }
        val pattern = Regex("^videos/${Regex.escape(videoId.toString())}/raw/source\\.[A-Za-z0-9]+$")
        require(pattern.matches(sourceObject.key)) {
            "sourceUrl must be canonical /file/private/videos/$videoId/raw/source.{ext} and match videoId=$videoId"
        }
    }

    private fun requireCanonicalSubtitleUrl(
        videoId: Long,
        subtitle: MediaSubtitleInput,
        rawObject: FileObjectUrl,
    ) {
        require(rawObject.bucket == PRIVATE_BUCKET) {
            "subtitle rawUrl must use private bucket: /file/private/videos/$videoId/raw/subtitles/{language}.{format}"
        }
        require(subtitle.format == subtitle.format.lowercase()) {
            "subtitle format must be lowercase"
        }
        val pattern = Regex(
            "^videos/${Regex.escape(videoId.toString())}/raw/subtitles/" +
                "${Regex.escape(subtitle.language)}\\.${Regex.escape(subtitle.format)}$"
        )
        require(pattern.matches(rawObject.key)) {
            "subtitle rawUrl must be canonical /file/private/videos/$videoId/raw/subtitles/${subtitle.language}.${subtitle.format} and match videoId, language, and format"
        }
    }

    private fun defaultOutputPrefixUrl(videoId: Long): String = "/file/public/videos/$videoId/"

    private companion object {
        const val PRIVATE_BUCKET = "private"
        val SUBTITLE_LANGUAGE_PATTERN = Regex("^[A-Za-z0-9_-]+$")
        val SUBTITLE_FORMAT_PATTERN = Regex("^[a-z0-9]+$")
    }
}
