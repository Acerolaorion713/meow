package com.meow.content.entity

import java.time.OffsetDateTime

data class Tutorials(
    var id: Long? = null,
    var communityId: Long = 0,
    var authorUserId: Long = 0,
    var title: String = "",
    var summary: String? = null,
    var coverUrl: String? = null,
    var coverUpdatedAt: OffsetDateTime? = null,
    var sourceUrl: String? = null,
    var sourceUpdatedAt: OffsetDateTime? = null,
    var publicSourceUrl: String? = null,
    var publicSourceUpdatedAt: OffsetDateTime? = null,
    var primaryVideoId: Long? = null,
    var primaryVideoUpdatedAt: OffsetDateTime? = null,
    var status: String = "DRAFT",
    var reviewStatus: String = "DRAFT",
    var reviewedBy: Long? = null,
    var reviewedAt: OffsetDateTime? = null,
    var rejectedReason: String? = null,
    var publishedAt: OffsetDateTime? = null,
    var createdAt: OffsetDateTime? = null,
    var updatedAt: OffsetDateTime? = null,
    var deletedAt: OffsetDateTime? = null,
)
