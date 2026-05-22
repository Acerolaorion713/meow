package com.meow.content.entity

import java.time.LocalDateTime

data class MediaPipelines(
    var id: Long? = null,
    var pipelineId: String = "",
    var tutorialId: Long = 0,
    var videoId: Long = 0,
    var sourceUrl: String = "",
    var outputPrefixUrl: String = "",
    var status: String = "CREATED",
    var submittedBy: Long = 0,
    var submittedAt: LocalDateTime? = null,
    var completedAt: LocalDateTime? = null,
    var errorMessage: String? = null,
    var reviewRecordId: Long? = null,
    var createdAt: LocalDateTime? = null,
    var updatedAt: LocalDateTime? = null,
)
