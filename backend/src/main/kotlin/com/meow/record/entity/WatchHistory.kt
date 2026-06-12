package com.meow.record.entity

import java.time.OffsetDateTime

data class WatchHistory(
    var id: Long? = null,
    var userId: Long = 0,
    var tutorialId: Long = 0,
    var positionMs: Long = 0,
    var currentStepIndex: Int? = null,
    var visitedAt: OffsetDateTime? = null,
    var createdAt: OffsetDateTime? = null,
    var updatedAt: OffsetDateTime? = null,
)
