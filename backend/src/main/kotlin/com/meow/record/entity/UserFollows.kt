package com.meow.record.entity

import java.time.LocalDateTime

data class UserFollows(
    var id: Long? = null,
    var followerUserId: Long = 0,
    var targetUserId: Long = 0,
    var createdAt: LocalDateTime? = null,
)
