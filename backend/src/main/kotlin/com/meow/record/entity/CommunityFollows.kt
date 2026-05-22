package com.meow.record.entity

import java.time.OffsetDateTime

data class CommunityFollows(
    var id: Long? = null,
    var userId: Long = 0,
    var communityId: Long = 0,
    var createdAt: OffsetDateTime? = null,
)
