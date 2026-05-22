package com.meow.record.entity

import java.time.OffsetDateTime

data class UserFollows(
    var id: Long? = null,
    var followerUserId: Long = 0,
    var targetUserId: Long = 0,
    var createdAt: OffsetDateTime? = null,
)
