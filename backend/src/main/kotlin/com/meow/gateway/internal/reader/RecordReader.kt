package com.meow.gateway.internal.reader

import com.meow.gateway.internal.mapper.record.LikesMapper
import com.meow.gateway.internal.mapper.record.SavesMapper
import com.meow.gateway.internal.mapper.record.UserNotesMapper
import com.meow.gateway.internal.mapper.record.UserFollowsMapper
import com.meow.gateway.internal.mapper.record.UserTutorialProgressMapper
import com.meow.gateway.internal.mapper.record.WatchHistoryMapper
import com.meow.record.entity.Likes
import com.meow.record.entity.Saves
import com.meow.record.entity.UserFollows
import com.meow.record.entity.UserNote
import com.meow.record.entity.UserTutorialProgress
import com.meow.record.entity.WatchHistory
import org.springframework.stereotype.Component

@Component
class RecordReader(
    private val likesMapper: LikesMapper,
    private val savesMapper: SavesMapper,
    private val userNotesMapper: UserNotesMapper,
    private val userFollowsMapper: UserFollowsMapper,
    private val progressMapper: UserTutorialProgressMapper,
    private val watchHistoryMapper: WatchHistoryMapper,
) {
    fun countLikes(tutorialIds: Set<Long>): Map<Long, Long> =
        if (tutorialIds.isEmpty()) emptyMap() else likesMapper.countByTutorialIds(tutorialIds.toList()).associate { it.tutorialId to it.count }

    fun countSaves(tutorialIds: Set<Long>): Map<Long, Long> =
        if (tutorialIds.isEmpty()) emptyMap() else savesMapper.countByTutorialIds(tutorialIds.toList()).associate { it.tutorialId to it.count }

    fun likedTutorialIds(userId: Long, tutorialIds: Set<Long>): Set<Long> =
        if (tutorialIds.isEmpty()) emptySet() else likesMapper.findLikedTutorialIds(userId, tutorialIds.toList()).toSet()

    fun savedTutorialIds(userId: Long, tutorialIds: Set<Long>): Set<Long> =
        if (tutorialIds.isEmpty()) emptySet() else savesMapper.findSavedTutorialIds(userId, tutorialIds.toList()).toSet()

    fun countFollowers(userIds: Set<Long>): Map<Long, Long> =
        if (userIds.isEmpty()) emptyMap() else userFollowsMapper.countByTargetUserIds(userIds.toList()).associate { it.userId to it.count }

    fun followedUserIds(viewerUserId: Long, userIds: Set<Long>): Set<Long> =
        if (userIds.isEmpty()) emptySet() else userFollowsMapper.findFollowedUserIds(viewerUserId, userIds.toList()).toSet()

    fun findProgress(userId: Long, tutorialId: Long): UserTutorialProgress? =
        progressMapper.findByUserAndTutorial(userId, tutorialId)

    fun findProgressByTutorialIds(userId: Long, tutorialIds: Set<Long>): Map<Long, UserTutorialProgress> =
        if (tutorialIds.isEmpty()) emptyMap() else progressMapper.findByUserAndTutorialIds(userId, tutorialIds.toList()).associateBy { it.tutorialId }

    fun findNote(userId: Long, tutorialId: Long): UserNote? =
        userNotesMapper.findByUserAndTutorial(userId, tutorialId)

    fun listRecentProgress(userId: Long, limit: Int): List<UserTutorialProgress> =
        progressMapper.listRecentByUser(userId, limit)

    fun findHistory(userId: Long, tutorialId: Long): WatchHistory? =
        watchHistoryMapper.findByUserAndTutorial(userId, tutorialId)

    // --- Profile: saves ---
    fun listSavesByUserId(userId: Long, sort: String, tutorialIds: List<Long>?, limit: Int, offset: Int): List<Saves> =
        savesMapper.listByUserId(userId, sort, tutorialIds, limit, offset)

    fun countSavesByUserId(userId: Long, tutorialIds: List<Long>?): Long =
        savesMapper.countByUserId(userId, tutorialIds)

    fun savedTutorialIdsByUserId(userId: Long): List<Long> =
        savesMapper.listTutorialIdsByUserId(userId)

    // --- Profile: likes ---
    fun listLikesByUserId(userId: Long, tutorialIds: List<Long>?, limit: Int, offset: Int): List<Likes> =
        likesMapper.listByUserId(userId, tutorialIds, limit, offset)

    fun countLikesByUserId(userId: Long, tutorialIds: List<Long>?): Long =
        likesMapper.countByUserId(userId, tutorialIds)

    fun likedTutorialIdsByUserId(userId: Long): List<Long> =
        likesMapper.listTutorialIdsByUserId(userId)

    // --- Profile: following users ---
    fun listFollowedUsersByFollowerUserId(followerUserId: Long, limit: Int, offset: Int): List<UserFollows> =
        userFollowsMapper.listByFollowerUserId(followerUserId, limit, offset)

    fun countFollowedUsersByFollowerUserId(followerUserId: Long): Long =
        userFollowsMapper.countByFollowerUserId(followerUserId)

    // --- Profile: learning progress ---
    fun listProgressByUserId(userId: Long, status: String?, sort: String?, tutorialIds: List<Long>?, limit: Int, offset: Int): List<UserTutorialProgress> =
        progressMapper.listByUserId(userId, status, sort, tutorialIds, limit, offset)

    fun countProgressByUserId(userId: Long, status: String?, tutorialIds: List<Long>?): Long =
        progressMapper.countByUserId(userId, status, tutorialIds)

    fun progressTutorialIdsByUserId(userId: Long, status: String?): List<Long> =
        progressMapper.listTutorialIdsByUserId(userId, status)

    // --- Profile: notes ---
    fun listNotesByUserId(userId: Long, tutorialIds: List<Long>?, limit: Int, offset: Int): List<UserNote> =
        userNotesMapper.listByUserId(userId, tutorialIds, limit, offset)

    fun countNotesByUserId(userId: Long, tutorialIds: List<Long>?): Long =
        userNotesMapper.countByUserId(userId, tutorialIds)

    fun noteTutorialIdsByUserId(userId: Long): List<Long> =
        userNotesMapper.listTutorialIdsByUserId(userId)

    fun countNotesByUserId(userId: Long): Long =
        userNotesMapper.countByUserId(userId, null)

    // --- Profile: history ---
    fun listHistoryByUserId(userId: Long, tutorialIds: List<Long>?, limit: Int, offset: Int): List<WatchHistory> =
        watchHistoryMapper.listByUserId(userId, tutorialIds, limit, offset)

    fun countHistoryByUserId(userId: Long, tutorialIds: List<Long>?): Long =
        watchHistoryMapper.countByUserId(userId, tutorialIds)

    fun historyTutorialIdsByUserId(userId: Long): List<Long> =
        watchHistoryMapper.listTutorialIdsByUserId(userId)
}
