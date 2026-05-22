package com.meow.content.entity

import java.time.LocalDateTime

data class CommunityMembers(
    var id: Long? = null,
    var communityId: Long = 0,
    var userId: Long = 0,
    var role: String = "OWNER",
    var status: String = "ACTIVE",
    var createdAt: LocalDateTime? = null,
    var updatedAt: LocalDateTime? = null,
)
