package com.meow.content.entity

import java.time.OffsetDateTime

data class Videos(
    var id: Long? = null,
    var tutorialId: Long = 0,
    var title: String? = null,
    var role: String = "PRIMARY",
    var sortOrder: Int = 0,
    var sourceUrl: String? = null,
    var sourceUploadedAt: OffsetDateTime? = null,
    var playbackUrl: String? = null,
    var posterUrl: String? = null,
    var playbackType: String = "HLS",
    var durationMs: Long? = null,
    var width: Int? = null,
    var height: Int? = null,
    var mediaSubmittedAt: OffsetDateTime? = null,
    var mediaCompletedAt: OffsetDateTime? = null,
    var status: String = "CREATED",
    var createdAt: OffsetDateTime? = null,
    var updatedAt: OffsetDateTime? = null,
    var deletedAt: OffsetDateTime? = null,
)
