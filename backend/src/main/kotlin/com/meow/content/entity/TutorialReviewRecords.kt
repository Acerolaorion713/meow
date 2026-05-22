package com.meow.content.entity

import java.time.OffsetDateTime

data class TutorialReviewRecords(
    var id: Long? = null,
    var tutorialId: Long = 0,
    var communityId: Long = 0,
    var actorUserId: Long = 0,
    var action: String = "SUBMIT",
    var reason: String? = null,
    var createdAt: OffsetDateTime? = null,
)
