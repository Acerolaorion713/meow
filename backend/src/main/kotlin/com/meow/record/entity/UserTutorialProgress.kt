package com.meow.record.entity

import java.time.LocalDateTime

data class UserTutorialProgress(
    var id: Long? = null,
    var userId: Long = 0,
    var tutorialId: Long = 0,
    var lastPositionMs: Long = 0,
    var progressPercent: Double = 0.0,
    var currentStepIndex: Int? = null,
    var firstViewedAt: LocalDateTime? = null,
    var lastViewedAt: LocalDateTime? = null,
    var completedAt: LocalDateTime? = null,
    var status: String = "IN_PROGRESS",
    var createdAt: LocalDateTime? = null,
    var updatedAt: LocalDateTime? = null,
)
