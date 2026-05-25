package com.meow.media.pipeline

import java.time.Clock
import java.time.format.DateTimeFormatter
import java.util.UUID

class PipelineIdGenerator(
    private val clock: Clock = Clock.systemUTC(),
    private val uuidSupplier: () -> UUID = { UUID.randomUUID() },
) {
    fun generate(videoId: Long): String {
        require(videoId > 0) { "videoId must be positive" }
        val timestamp = FORMATTER.format(clock.instant())
        val shortUuid = uuidSupplier().toString().replace("-", "").take(12)
        return "media-video-$videoId-$timestamp-$shortUuid"
    }

    private companion object {
        val FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMddHHmmss")
            .withZone(java.time.ZoneOffset.UTC)
    }
}
