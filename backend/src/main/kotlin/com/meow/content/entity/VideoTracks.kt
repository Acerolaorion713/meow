package com.meow.content.entity

import java.time.LocalDateTime

data class VideoTracks(
    var id: Long? = null,
    var videoId: Long = 0,
    var language: String = "",
    var label: String? = null,
    var kind: String = "SUBTITLE",
    var isDefault: Boolean = false,
    var rawUrl: String? = null,
    var rawUploadedAt: LocalDateTime? = null,
    var vttUrl: String? = null,
    var vttUpdatedAt: LocalDateTime? = null,
    var status: String = "CREATED",
    var createdAt: LocalDateTime? = null,
    var updatedAt: LocalDateTime? = null,
)
