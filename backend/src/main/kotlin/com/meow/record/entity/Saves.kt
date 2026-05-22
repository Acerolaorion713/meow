package com.meow.record.entity

import java.time.OffsetDateTime

data class Saves(
    var id: Long? = null,
    var userId: Long = 0,
    var tutorialId: Long = 0,
    var createdAt: OffsetDateTime? = null,
)
