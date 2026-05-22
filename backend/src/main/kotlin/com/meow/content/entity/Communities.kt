package com.meow.content.entity

import java.time.LocalDateTime

data class Communities(
    var id: Long? = null,
    var name: String = "",
    var slug: String = "",
    var description: String? = null,
    var coverUrl: String? = null,
    var status: String = "ACTIVE",
    var createdBy: Long = 0,
    var createdAt: LocalDateTime? = null,
    var updatedAt: LocalDateTime? = null,
    var deletedAt: LocalDateTime? = null,
)
