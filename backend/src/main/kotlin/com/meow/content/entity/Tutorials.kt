package com.meow.content.entity

import java.time.LocalDateTime

data class Tutorials(
    var id: Long? = null,
    var communityId: Long = 0,
    var authorUserId: Long = 0,
    var title: String = "",
    var summary: String? = null,
    var coverUrl: String? = null,
    var coverUpdatedAt: LocalDateTime? = null,
    var sourceUrl: String? = null,
    var sourceUpdatedAt: LocalDateTime? = null,
    var publicSourceUrl: String? = null,
    var publicSourceUpdatedAt: LocalDateTime? = null,
    var primaryVideoId: Long? = null,
    var primaryVideoUpdatedAt: LocalDateTime? = null,
    var status: String = "DRAFT",
    var reviewStatus: String = "DRAFT",
    var reviewedBy: Long? = null,
    var reviewedAt: LocalDateTime? = null,
    var rejectedReason: String? = null,
    var publishedAt: LocalDateTime? = null,
    var createdAt: LocalDateTime? = null,
    var updatedAt: LocalDateTime? = null,
    var deletedAt: LocalDateTime? = null,
)
