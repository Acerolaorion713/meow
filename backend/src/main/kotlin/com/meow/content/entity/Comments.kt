package com.meow.content.entity

import java.time.LocalDateTime

data class Comments(
    var id: Long? = null,
    var tutorialId: Long = 0,
    var parentId: Long? = null,
    var rootId: Long? = null,
    var authorUserId: Long = 0,
    var content: String = "",
    var status: String = "NORMAL",
    var createdAt: LocalDateTime? = null,
    var updatedAt: LocalDateTime? = null,
    var deletedAt: LocalDateTime? = null,
)
