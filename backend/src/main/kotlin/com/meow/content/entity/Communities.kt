package com.meow.content.entity

import java.time.OffsetDateTime

data class Communities(
    var id: Long? = null,
    var name: String = "",
    var slug: String = "",
    var description: String? = null,
    var coverUrl: String? = null,
    var status: String = "ACTIVE",
    var createdBy: Long = 0,
    var createdAt: OffsetDateTime? = null,
    var updatedAt: OffsetDateTime? = null,
    var deletedAt: OffsetDateTime? = null,
)
