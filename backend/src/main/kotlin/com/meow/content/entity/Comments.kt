package com.meow.content.entity

import java.time.OffsetDateTime

data class Comments(
    var id: Long? = null,
    var tutorialId: Long = 0,
    var parentId: Long? = null,
    var rootId: Long? = null,
    var authorUserId: Long = 0,
    var content: String = "",
    var status: String = "NORMAL",
    var createdAt: OffsetDateTime? = null,
    var updatedAt: OffsetDateTime? = null,
    var deletedAt: OffsetDateTime? = null,
)
