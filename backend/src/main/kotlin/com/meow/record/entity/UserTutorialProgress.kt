package com.meow.record.entity

import java.time.OffsetDateTime

data class UserTutorialProgress(
    var id: Long? = null,
    var userId: Long = 0,
    var tutorialId: Long = 0,
    var lastPositionMs: Long = 0,
    var progressPercent: Double = 0.0,
    var currentStepIndex: Int? = null,
    var firstViewedAt: OffsetDateTime? = null,
    var lastViewedAt: OffsetDateTime? = null,
    var completedAt: OffsetDateTime? = null,
    var status: String = "IN_PROGRESS",
    var createdAt: OffsetDateTime? = null,
    var updatedAt: OffsetDateTime? = null,
)
