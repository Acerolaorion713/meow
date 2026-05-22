package com.meow.content.entity

import java.time.OffsetDateTime

data class VideoTracks(
    var id: Long? = null,
    var videoId: Long = 0,
    var language: String = "",
    var label: String? = null,
    var kind: String = "SUBTITLE",
    var isDefault: Boolean = false,
    var rawUrl: String? = null,
    var rawUploadedAt: OffsetDateTime? = null,
    var vttUrl: String? = null,
    var vttUpdatedAt: OffsetDateTime? = null,
    var status: String = "CREATED",
    var createdAt: OffsetDateTime? = null,
    var updatedAt: OffsetDateTime? = null,
)
