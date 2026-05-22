package com.meow.content.entity

import java.time.OffsetDateTime

data class CommunityMembers(
    var id: Long? = null,
    var communityId: Long = 0,
    var userId: Long = 0,
    var role: String = "OWNER",
    var status: String = "ACTIVE",
    var createdAt: OffsetDateTime? = null,
    var updatedAt: OffsetDateTime? = null,
)
