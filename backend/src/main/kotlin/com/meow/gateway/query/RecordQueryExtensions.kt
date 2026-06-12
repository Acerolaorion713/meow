package com.meow.gateway.query

import com.meow.record.entity.UserTutorialProgress
import com.meow.record.entity.UserNote

data class CountTutorialEngagementQuery(val tutorialIds: Set<Long>)
data class FindViewerTutorialStateQuery(val userId: Long, val tutorialIds: Set<Long>)
data class CountUserFollowersQuery(val userIds: Set<Long>)
data class FindViewerFollowStateQuery(val viewerUserId: Long, val userIds: Set<Long>)
data class FindTutorialProgressQuery(val userId: Long, val tutorialId: Long)
data class FindTutorialProgressByIdsQuery(val userId: Long, val tutorialIds: Set<Long>)
data class FindTutorialNoteQuery(val userId: Long, val tutorialId: Long)
data class ListRecentProgressQuery(val userId: Long, val limit: Int)

data class TutorialEngagementCounts(
    val likeCounts: Map<Long, Long>,
    val saveCounts: Map<Long, Long>,
    val commentCounts: Map<Long, Long>,
)

data class ViewerTutorialState(
    val likedTutorialIds: Set<Long>,
    val savedTutorialIds: Set<Long>,
)

fun DataQuery.countTutorialEngagement(query: CountTutorialEngagementQuery): TutorialEngagementCounts =
    TutorialEngagementCounts(
        likeCounts = recordReader.countLikes(query.tutorialIds),
        saveCounts = recordReader.countSaves(query.tutorialIds),
        commentCounts = workspaceReader.countComments(query.tutorialIds),
    )

fun DataQuery.findViewerTutorialState(query: FindViewerTutorialStateQuery): ViewerTutorialState =
    ViewerTutorialState(
        likedTutorialIds = recordReader.likedTutorialIds(query.userId, query.tutorialIds),
        savedTutorialIds = recordReader.savedTutorialIds(query.userId, query.tutorialIds),
    )

fun DataQuery.countUserFollowers(query: CountUserFollowersQuery): Map<Long, Long> =
    recordReader.countFollowers(query.userIds)

fun DataQuery.findViewerFollowState(query: FindViewerFollowStateQuery): Set<Long> =
    recordReader.followedUserIds(query.viewerUserId, query.userIds)

fun DataQuery.findTutorialProgress(query: FindTutorialProgressQuery): UserTutorialProgress? =
    recordReader.findProgress(query.userId, query.tutorialId)

fun DataQuery.findTutorialProgressByIds(query: FindTutorialProgressByIdsQuery): Map<Long, UserTutorialProgress> =
    recordReader.findProgressByTutorialIds(query.userId, query.tutorialIds)

fun DataQuery.findTutorialNote(query: FindTutorialNoteQuery): UserNote? =
    recordReader.findNote(query.userId, query.tutorialId)

fun DataQuery.listRecentProgress(query: ListRecentProgressQuery): List<UserTutorialProgress> =
    recordReader.listRecentProgress(query.userId, query.limit)
