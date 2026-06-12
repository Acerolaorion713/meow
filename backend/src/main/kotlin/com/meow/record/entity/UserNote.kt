package com.meow.record.entity

import java.time.OffsetDateTime

data class UserNote(
    var id: Long? = null,
    var userId: Long = 0,
    var tutorialId: Long = 0,
    var content: String = "",
    var contentType: String = "MARKDOWN",
    var createdAt: OffsetDateTime? = null,
    var updatedAt: OffsetDateTime? = null,
)
