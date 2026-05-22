package com.meow.content.entity

import java.time.LocalDateTime

data class Videos(
    var id: Long? = null,
    var tutorialId: Long = 0,
    var title: String? = null,
    var role: String = "PRIMARY",
    var sortOrder: Int = 0,
    var sourceUrl: String? = null,
    var sourceUploadedAt: LocalDateTime? = null,
    var playbackUrl: String? = null,
    var posterUrl: String? = null,
    var playbackType: String = "HLS",
    var durationMs: Long? = null,
    var width: Int? = null,
    var height: Int? = null,
    var mediaSubmittedAt: LocalDateTime? = null,
    var mediaCompletedAt: LocalDateTime? = null,
    var status: String = "CREATED",
    var createdAt: LocalDateTime? = null,
    var updatedAt: LocalDateTime? = null,
    var deletedAt: LocalDateTime? = null,
)
