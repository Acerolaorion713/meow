package com.meow.gateway.internal.reader

import com.meow.gateway.internal.mapper.record.LikesMapper
import com.meow.gateway.internal.mapper.record.SavesMapper
import com.meow.gateway.internal.mapper.record.UserFollowsMapper
import com.meow.gateway.internal.mapper.record.UserTutorialProgressMapper
import com.meow.record.entity.UserTutorialProgress
import org.springframework.stereotype.Component

@Component
class RecordReader(
    private val likesMapper: LikesMapper,
    private val savesMapper: SavesMapper,
    private val userFollowsMapper: UserFollowsMapper,
    private val progressMapper: UserTutorialProgressMapper,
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

    fun listRecentProgress(userId: Long, limit: Int): List<UserTutorialProgress> =
        progressMapper.listRecentByUser(userId, limit)
}
