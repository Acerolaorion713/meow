package com.meow.profile.service.impl

import com.meow.common.exception.ApiErrorCodes
import com.meow.common.exception.BusinessException
import com.meow.common.util.PasswordUtil
import com.meow.common.util.SecurityUtil
import com.meow.content.entity.Tutorials
import com.meow.gateway.DataGateway
import com.meow.gateway.query.CountProfileStatsQuery
import com.meow.gateway.query.FindLoginCredentialByUserIdQuery
import com.meow.gateway.query.FindUserByIdQuery
import com.meow.gateway.query.FindUsersByIdsQuery
import com.meow.gateway.query.FindViewerFollowStateQuery
import com.meow.gateway.query.ListProfileFollowingCommunitiesQuery
import com.meow.gateway.query.ListProfileFollowingUsersQuery
import com.meow.gateway.query.ListProfileLearningQuery
import com.meow.gateway.query.ListProfileNotesQuery
import com.meow.gateway.query.ListProfileHistoryQuery
import com.meow.gateway.query.ListProfileLikesQuery
import com.meow.gateway.query.ListProfileSavesQuery
import com.meow.gateway.query.ListProfileSubmissionsQuery
import com.meow.gateway.query.ListPublicTutorialsQuery
import com.meow.gateway.query.FindResourceByUrlQuery
import com.meow.gateway.query.PageResult
import com.meow.gateway.query.UserAccountSnapshot
import com.meow.gateway.query.findResourceByUrl
import com.meow.gateway.query.countProfileStats
import com.meow.gateway.query.findLoginCredentialByUserId
import com.meow.gateway.query.findUserById
import com.meow.gateway.query.findUsersByIds
import com.meow.gateway.query.findViewerFollowState
import com.meow.gateway.query.listProfileFollowingCommunities
import com.meow.gateway.query.listProfileFollowingUsers
import com.meow.gateway.query.listProfileLearning
import com.meow.gateway.query.listProfileLikes
import com.meow.gateway.query.listProfileNotes
import com.meow.gateway.query.listProfileHistory
import com.meow.gateway.query.listProfileSaves
import com.meow.gateway.query.listProfileSubmissions
import com.meow.gateway.query.listPublicTutorials
import com.meow.gateway.transaction.BatchDeleteLearningProgressCommand
import com.meow.gateway.transaction.BatchDeleteLearningProgressResult
import com.meow.gateway.transaction.BatchDeleteProfileNotesCommand
import com.meow.gateway.transaction.BatchDeleteProfileNotesResult
import com.meow.gateway.transaction.BatchDeleteWatchHistoryCommand
import com.meow.gateway.transaction.BatchDeleteWatchHistoryResult
import com.meow.gateway.transaction.ClearLearningProgressCommand
import com.meow.gateway.transaction.ClearLearningProgressResult
import com.meow.gateway.transaction.ClearProfileNotesCommand
import com.meow.gateway.transaction.ClearProfileNotesResult
import com.meow.gateway.transaction.ClearWatchHistoryCommand
import com.meow.gateway.transaction.ClearWatchHistoryResult
import com.meow.gateway.transaction.DeleteProfileNoteCommand
import com.meow.gateway.transaction.DeleteLearningProgressCommand
import com.meow.gateway.transaction.DeleteWatchHistoryCommand
import com.meow.gateway.transaction.DisableUserCommand
import com.meow.gateway.transaction.DisableUserResult
import com.meow.gateway.transaction.ResetUserPasswordCommand
import com.meow.gateway.transaction.ResetUserPasswordResult
import com.meow.gateway.transaction.SetUserFollowCommand
import com.meow.gateway.transaction.UpdateUserProfileCommand
import com.meow.gateway.transaction.UpdateUserProfileResult
import com.meow.gateway.transaction.batchDeleteLearningProgress
import com.meow.gateway.transaction.batchDeleteProfileNotes
import com.meow.gateway.transaction.batchDeleteWatchHistory
import com.meow.gateway.transaction.clearLearningProgress
import com.meow.gateway.transaction.clearProfileNotes
import com.meow.gateway.transaction.clearWatchHistory
import com.meow.gateway.transaction.deleteLearningProgress
import com.meow.gateway.transaction.deleteProfileNote
import com.meow.gateway.transaction.deleteWatchHistory
import com.meow.gateway.transaction.disableUser
import com.meow.gateway.transaction.resetUserPassword
import com.meow.gateway.transaction.setUserFollow
import com.meow.gateway.transaction.updateUserProfile
import com.meow.profile.dto.ProfileDtos
import com.meow.profile.service.ProfileService
import com.meow.record.entity.CommunityFollows
import com.meow.record.entity.Likes
import com.meow.record.entity.Saves
import com.meow.record.entity.UserFollows
import com.meow.record.entity.UserNote
import com.meow.record.entity.UserTutorialProgress
import com.meow.record.entity.WatchHistory
import java.time.LocalDateTime
import org.springframework.stereotype.Service

@Service
class ProfileServiceImpl(
    private val dataGateway: DataGateway,
    private val passwordUtil: PasswordUtil,
) : ProfileService {

    // ──────────────────────────────────────────────
    // 7.1  Get current user profile overview
    // ──────────────────────────────────────────────
    override fun getProfileOverview(): ProfileDtos.ProfileOverviewResponse {
        val userId = SecurityUtil.getCurrentUserId()
        val user = requireProfileOverviewUser(userId)
        val stats = dataGateway.query.countProfileStats(CountProfileStatsQuery(userId))
        return ProfileDtos.ProfileOverviewResponse(
            user = user.toProfileUserResponse(),
            stats = ProfileDtos.ProfileStatsResponse(
                learningCount = stats.learningCount,
                completedLearningCount = stats.completedLearningCount,
                savedTutorialCount = stats.savedTutorialCount,
                likedTutorialCount = stats.likedTutorialCount,
                followingUserCount = stats.followingUserCount,
                followingCommunityCount = stats.followingCommunityCount,
                submissionCount = stats.submissionCount,
            ),
        )
    }

    // ──────────────────────────────────────────────
    // 7.2  Update profile (nickname / avatarUrl)
    // ──────────────────────────────────────────────
    override fun updateProfile(request: ProfileDtos.UpdateProfileRequest): ProfileDtos.ProfileUserResponse {
        val userId = SecurityUtil.getCurrentUserId()
        val currentUser = requireActiveUser(userId)

        // Validate and resolve nickname
        val nickname = request.nickname?.trim()?.takeIf { it.isNotEmpty() }
        if (nickname != null && (nickname.length < 1 || nickname.length > 50)) {
            throw BusinessException(ApiErrorCodes.PARAM_INVALID, "nickname must be 1-50 characters")
        }
        val resolvedNickname = nickname ?: currentUser.nickname

        // Resolve avatarUrl:
        // - clearAvatar=true → clear avatar (set to null)
        // - avatarUrl is a non-empty string → validate and set
        // - otherwise → keep current
        val resolvedAvatarUrl: String? = when {
            request.clearAvatar -> null
            !request.avatarUrl.isNullOrBlank() -> {
                validateAvatarUrl(userId, request.avatarUrl)
                request.avatarUrl
            }
            else -> currentUser.avatarUrl
        }
        val hasProfileBackgroundUrl = request.clearProfileBackground || request.profileBackgroundUrl != null
        val resolvedProfileBackgroundUrl: String? = when {
            request.clearProfileBackground -> null
            request.profileBackgroundUrl != null -> {
                if (request.profileBackgroundUrl.isBlank()) {
                    throw BusinessException(ApiErrorCodes.PARAM_INVALID, "profileBackgroundUrl is invalid")
                }
                validateProfileBackgroundUrl(userId, request.profileBackgroundUrl)
                request.profileBackgroundUrl
            }
            else -> currentUser.profileBackgroundUrl
        }

        val result = dataGateway.transaction.updateUserProfile(
            UpdateUserProfileCommand(
                userId = userId,
                nickname = resolvedNickname,
                avatarUrl = resolvedAvatarUrl,
                hasProfileBackgroundUrl = hasProfileBackgroundUrl,
                profileBackgroundUrl = resolvedProfileBackgroundUrl,
            ),
        )
        if (result == UpdateUserProfileResult.UserNotFound) {
            throw BusinessException(ApiErrorCodes.NOT_FOUND, "user not found")
        }
        val updated = requireActiveUser(userId)
        return updated.toProfileUserResponse()
    }

    // ──────────────────────────────────────────────
    // 7.3  Change password
    // ──────────────────────────────────────────────
    override fun changePassword(request: ProfileDtos.ChangePasswordRequest) {
        val userId = SecurityUtil.getCurrentUserId()
        requireActiveUser(userId)

        val credential = dataGateway.query.findLoginCredentialByUserId(FindLoginCredentialByUserIdQuery(userId))
            ?: throw BusinessException(ApiErrorCodes.ACCOUNT_OR_PASSWORD_ERROR, "account or password error")

        if (!passwordUtil.matches(request.currentPassword, credential.passwordHash)) {
            throw BusinessException(ApiErrorCodes.ACCOUNT_OR_PASSWORD_ERROR, "account or password error")
        }
        if (request.newPassword.length < 6 || request.newPassword.length > 128) {
            throw BusinessException(ApiErrorCodes.PARAM_INVALID, "new password must be 6-128 characters")
        }
        val newHash = passwordUtil.encode(request.newPassword)
        val now = LocalDateTime.now()
        val result = dataGateway.transaction.resetUserPassword(
            ResetUserPasswordCommand(userId, newHash, now, revokeRefreshSessions = true),
        )
        if (result == ResetUserPasswordResult.AuthNotFound) {
            throw BusinessException(ApiErrorCodes.ACCOUNT_OR_PASSWORD_ERROR, "account or password error")
        }
    }

    // ──────────────────────────────────────────────
    // 7.4  Soft-delete (disable) account
    // ──────────────────────────────────────────────
    override fun disableAccount(request: ProfileDtos.DisableAccountRequest) {
        val userId = SecurityUtil.getCurrentUserId()
        requireActiveUser(userId)

        val credential = dataGateway.query.findLoginCredentialByUserId(FindLoginCredentialByUserIdQuery(userId))
            ?: throw BusinessException(ApiErrorCodes.ACCOUNT_OR_PASSWORD_ERROR, "account or password error")

        if (!passwordUtil.matches(request.password, credential.passwordHash)) {
            throw BusinessException(ApiErrorCodes.ACCOUNT_OR_PASSWORD_ERROR, "account or password error")
        }
        if (request.confirmText != "注销账号") {
            throw BusinessException(ApiErrorCodes.PARAM_INVALID, "confirmText must be '注销账号'")
        }
        val result = dataGateway.transaction.disableUser(DisableUserCommand(userId, LocalDateTime.now()))
        if (result == DisableUserResult.UserNotFound) {
            throw BusinessException(ApiErrorCodes.NOT_FOUND, "user not found")
        }
    }

    // ──────────────────────────────────────────────
    // 9.1  List learning records
    // ──────────────────────────────────────────────
    override fun listLearning(
        page: Int,
        size: Int,
        status: String?,
        sort: String?,
        keyword: String?,
    ): ProfileDtos.PageResponse<ProfileDtos.ProfileLearningItem> {
        val userId = SecurityUtil.getCurrentUserId()
        val result = dataGateway.query.listProfileLearning(
            ListProfileLearningQuery(userId, status, sort, keyword, page, size),
        )
        val items = enrichLearningItems(result.items)
        return toPageResponse(result, items)
    }

    // ──────────────────────────────────────────────
    // 9.2  Delete single learning record
    // ──────────────────────────────────────────────
    override fun deleteLearning(tutorialId: Long) {
        val userId = SecurityUtil.getCurrentUserId()
        dataGateway.transaction.deleteLearningProgress(DeleteLearningProgressCommand(userId, tutorialId))
    }

    // ──────────────────────────────────────────────
    // 9.3  Batch delete learning records
    // ──────────────────────────────────────────────
    override fun batchDeleteLearning(request: ProfileDtos.BatchDeleteLearningRequest): ProfileDtos.BatchDeleteResult {
        val userId = SecurityUtil.getCurrentUserId()
        if (request.tutorialIds.isEmpty()) {
            return ProfileDtos.BatchDeleteResult(0)
        }
        val result = dataGateway.transaction.batchDeleteLearningProgress(
            BatchDeleteLearningProgressCommand(userId, request.tutorialIds),
        )
        return when (result) {
            is BatchDeleteLearningProgressResult.Deleted -> ProfileDtos.BatchDeleteResult(result.deletedCount)
        }
    }

    // ──────────────────────────────────────────────
    // 9.4  Clear all learning records
    // ──────────────────────────────────────────────
    override fun clearLearning(): ProfileDtos.BatchDeleteResult {
        val userId = SecurityUtil.getCurrentUserId()
        val result = dataGateway.transaction.clearLearningProgress(ClearLearningProgressCommand(userId))
        return when (result) {
            is ClearLearningProgressResult.Deleted -> ProfileDtos.BatchDeleteResult(result.deletedCount)
        }
    }

    override fun listNotes(
        page: Int,
        size: Int,
        keyword: String?,
    ): ProfileDtos.PageResponse<ProfileDtos.ProfileNoteItem> {
        val userId = SecurityUtil.getCurrentUserId()
        val result = dataGateway.query.listProfileNotes(ListProfileNotesQuery(userId, keyword, page, size))
        val items = enrichNoteItems(result.items)
        return toPageResponse(result, items)
    }

    override fun deleteNote(tutorialId: Long) {
        val userId = SecurityUtil.getCurrentUserId()
        dataGateway.transaction.deleteProfileNote(DeleteProfileNoteCommand(userId, tutorialId))
    }

    override fun batchDeleteNotes(request: ProfileDtos.BatchDeleteNotesRequest): ProfileDtos.BatchDeleteResult {
        val userId = SecurityUtil.getCurrentUserId()
        if (request.tutorialIds.isEmpty()) {
            return ProfileDtos.BatchDeleteResult(0)
        }
        val result = dataGateway.transaction.batchDeleteProfileNotes(
            BatchDeleteProfileNotesCommand(userId, request.tutorialIds),
        )
        return when (result) {
            is BatchDeleteProfileNotesResult.Deleted -> ProfileDtos.BatchDeleteResult(result.deletedCount)
        }
    }

    override fun clearNotes(): ProfileDtos.BatchDeleteResult {
        val userId = SecurityUtil.getCurrentUserId()
        val result = dataGateway.transaction.clearProfileNotes(ClearProfileNotesCommand(userId))
        return when (result) {
            is ClearProfileNotesResult.Deleted -> ProfileDtos.BatchDeleteResult(result.deletedCount)
        }
    }

    override fun listHistory(
        page: Int,
        size: Int,
        keyword: String?,
    ): ProfileDtos.PageResponse<ProfileDtos.ProfileHistoryItem> {
        val userId = SecurityUtil.getCurrentUserId()
        val result = dataGateway.query.listProfileHistory(ListProfileHistoryQuery(userId, keyword, page, size))
        val items = enrichHistoryItems(result.items)
        return toPageResponse(result, items)
    }

    override fun deleteHistory(tutorialId: Long) {
        val userId = SecurityUtil.getCurrentUserId()
        dataGateway.transaction.deleteWatchHistory(DeleteWatchHistoryCommand(userId, tutorialId))
    }

    override fun batchDeleteHistory(request: ProfileDtos.BatchDeleteHistoryRequest): ProfileDtos.BatchDeleteResult {
        val userId = SecurityUtil.getCurrentUserId()
        if (request.tutorialIds.isEmpty()) {
            return ProfileDtos.BatchDeleteResult(0)
        }
        val result = dataGateway.transaction.batchDeleteWatchHistory(
            BatchDeleteWatchHistoryCommand(userId, request.tutorialIds),
        )
        return when (result) {
            is BatchDeleteWatchHistoryResult.Deleted -> ProfileDtos.BatchDeleteResult(result.deletedCount)
        }
    }

    override fun clearHistory(): ProfileDtos.BatchDeleteResult {
        val userId = SecurityUtil.getCurrentUserId()
        val result = dataGateway.transaction.clearWatchHistory(ClearWatchHistoryCommand(userId))
        return when (result) {
            is ClearWatchHistoryResult.Deleted -> ProfileDtos.BatchDeleteResult(result.deletedCount)
        }
    }

    // ──────────────────────────────────────────────
    // 10.1  List saved tutorials
    // ──────────────────────────────────────────────
    override fun listSaves(
        page: Int,
        size: Int,
        sort: String?,
        keyword: String?,
    ): ProfileDtos.PageResponse<ProfileDtos.ProfileSaveItem> {
        val userId = SecurityUtil.getCurrentUserId()
        val result = dataGateway.query.listProfileSaves(ListProfileSavesQuery(userId, sort, keyword, page, size))
        val items = enrichSaveItems(result.items)
        return toPageResponse(result, items)
    }

    // ──────────────────────────────────────────────
    // 11.1  List liked tutorials
    // ──────────────────────────────────────────────
    override fun listLikes(
        page: Int,
        size: Int,
        keyword: String?,
    ): ProfileDtos.PageResponse<ProfileDtos.ProfileLikeItem> {
        val userId = SecurityUtil.getCurrentUserId()
        val result = dataGateway.query.listProfileLikes(ListProfileLikesQuery(userId, keyword, page, size))
        val items = enrichLikeItems(result.items)
        return toPageResponse(result, items)
    }

    // ──────────────────────────────────────────────
    // 11.2  List following users
    // ──────────────────────────────────────────────
    override fun listFollowingUsers(
        page: Int,
        size: Int,
    ): ProfileDtos.PageResponse<ProfileDtos.ProfileFollowUserItem> {
        val userId = SecurityUtil.getCurrentUserId()
        val result = dataGateway.query.listProfileFollowingUsers(ListProfileFollowingUsersQuery(userId, page, size))
        val items = enrichFollowingUserItems(result.items)
        return toPageResponse(result, items)
    }

    // ──────────────────────────────────────────────
    // 11.3  List following communities
    // ──────────────────────────────────────────────
    override fun listFollowingCommunities(
        page: Int,
        size: Int,
    ): ProfileDtos.PageResponse<ProfileDtos.ProfileFollowCommunityItem> {
        val userId = SecurityUtil.getCurrentUserId()
        val result = dataGateway.query.listProfileFollowingCommunities(
            ListProfileFollowingCommunitiesQuery(userId, page, size),
        )
        val items = enrichFollowingCommunityItems(result.items)
        return toPageResponse(result, items)
    }

    // ──────────────────────────────────────────────
    // 12.1  List submissions
    // ──────────────────────────────────────────────
    override fun listSubmissions(
        page: Int,
        size: Int,
        status: String?,
        reviewStatus: String?,
        sort: String?,
        keyword: String?,
    ): ProfileDtos.PageResponse<ProfileDtos.ProfileSubmissionItem> {
        val userId = SecurityUtil.getCurrentUserId()
        val result = dataGateway.query.listProfileSubmissions(
            ListProfileSubmissionsQuery(userId, status, reviewStatus, sort, keyword, page, size),
        )
        val items = enrichSubmissionItems(result.items)
        return toPageResponse(result, items)
    }

    // ──────────────────────────────────────────────
    // 14.1  Get public profile
    // ──────────────────────────────────────────────
    override fun getPublicProfile(userId: Long): ProfileDtos.PublicProfileResponse {
        val user = dataGateway.query.findUserById(FindUserByIdQuery(userId))
            ?: throw BusinessException(ApiErrorCodes.NOT_FOUND, "user not found")
        val viewerUserId = SecurityUtil.getCurrentUserIdOrNull()
        val viewerIsAdmin = SecurityUtil.getCurrentLoginUserOrNull()?.authorities?.any { it.authority == "ROLE_ADMIN" } == true
        if (user.status == "BANNED" && !viewerIsAdmin) {
            throw BusinessException(ApiErrorCodes.NOT_FOUND, "user not found")
        }
        if (user.status != "ACTIVE" && user.status != "BANNED") {
            throw BusinessException(ApiErrorCodes.NOT_FOUND, "user not found")
        }
        val authenticated = viewerUserId != null

        val publishedTutorialCount = dataGateway.query.workspaceReader.countPublishedTutorialsByAuthor(userId, null)
        val followerMap = dataGateway.query.recordReader.countFollowers(setOf(userId))
        val followerCount = followerMap[userId] ?: 0L
        val followingUserCount = dataGateway.query.recordReader.countFollowedUsersByFollowerUserId(userId)
        val followingCommunityCount = dataGateway.query.communityFollowReader.countFollowedCommunities(
            userId,
            dataGateway.query.communityReader.listActiveIds(),
        )

        val self = viewerUserId == userId
        val followed = if (authenticated && !self) {
            val followedSet = dataGateway.query.findViewerFollowState(
                FindViewerFollowStateQuery(viewerUserId!!, setOf(userId)),
            )
            followedSet.contains(userId)
        } else {
            false
        }

        return ProfileDtos.PublicProfileResponse(
            user = ProfileDtos.PublicUserResponse(
                id = user.userId,
                username = user.username,
                nickname = user.nickname,
                avatarUrl = user.avatarUrl,
                profileBackgroundUrl = user.profileBackgroundUrl,
                level = user.level,
                createdAt = user.createdAt?.toString(),
            ),
            stats = ProfileDtos.PublicUserStatsResponse(
                publishedTutorialCount = publishedTutorialCount,
                followerCount = followerCount,
                followingUserCount = followingUserCount,
                followingCommunityCount = followingCommunityCount,
            ),
            viewerState = ProfileDtos.ViewerStateResponse(
                authenticated = authenticated,
                self = self,
                followed = followed,
            ),
            adminState = if (viewerIsAdmin) {
                ProfileDtos.UserAdminStateResponse(
                    status = user.status,
                    canBan = user.status == "ACTIVE" && user.role != "ADMIN" && viewerUserId != user.userId,
                    canUnban = user.status == "BANNED",
                )
            } else {
                null
            },
        )
    }

    // ──────────────────────────────────────────────
    // 14.2  List public tutorials
    // ──────────────────────────────────────────────
    override fun listPublicTutorials(
        userId: Long,
        page: Int,
        size: Int,
        sort: String?,
        keyword: String?,
    ): ProfileDtos.PageResponse<ProfileDtos.PublicTutorialItem> {
        val user = dataGateway.query.findUserById(FindUserByIdQuery(userId))
            ?: throw BusinessException(ApiErrorCodes.NOT_FOUND, "user not found")
        val viewerIsAdmin = SecurityUtil.getCurrentLoginUserOrNull()?.authorities?.any { it.authority == "ROLE_ADMIN" } == true
        if (user.status == "BANNED" && !viewerIsAdmin) {
            throw BusinessException(ApiErrorCodes.NOT_FOUND, "user not found")
        }
        if (user.status != "ACTIVE" && user.status != "BANNED") {
            throw BusinessException(ApiErrorCodes.NOT_FOUND, "user not found")
        }

        val result = dataGateway.query.listPublicTutorials(
            ListPublicTutorialsQuery(userId, sort, keyword, page, size),
        )
        val items = enrichPublicTutorialItems(result.items)
        return toPageResponse(result, items)
    }

    // ──────────────────────────────────────────────
    // 14.3  Follow user
    // ──────────────────────────────────────────────
    override fun followUser(userId: Long): ProfileDtos.FollowStateResponse {
        val currentUserId = SecurityUtil.getCurrentUserId()
        if (currentUserId == userId) {
            throw BusinessException(ApiErrorCodes.SELF_OPERATION_NOT_ALLOWED, "cannot follow yourself")
        }
        dataGateway.query.findUserById(FindUserByIdQuery(userId))
            ?: throw BusinessException(ApiErrorCodes.NOT_FOUND, "user not found")

        dataGateway.transaction.setUserFollow(SetUserFollowCommand(currentUserId, userId, followed = true))
        val followerCount = dataGateway.query.recordReader.countFollowers(setOf(userId))[userId] ?: 0L
        return ProfileDtos.FollowStateResponse(followed = true, followerCount = followerCount)
    }

    // ──────────────────────────────────────────────
    // 14.4  Unfollow user
    // ──────────────────────────────────────────────
    override fun unfollowUser(userId: Long): ProfileDtos.FollowStateResponse {
        val currentUserId = SecurityUtil.getCurrentUserId()
        dataGateway.transaction.setUserFollow(SetUserFollowCommand(currentUserId, userId, followed = false))
        val followerCount = dataGateway.query.recordReader.countFollowers(setOf(userId))[userId] ?: 0L
        return ProfileDtos.FollowStateResponse(followed = false, followerCount = followerCount)
    }

    // ──────────────────────────────────────────────
    // Private helpers
    // ──────────────────────────────────────────────

    private fun requireActiveUser(userId: Long): UserAccountSnapshot {
        val user = dataGateway.query.findUserById(FindUserByIdQuery(userId))
            ?: throw BusinessException(ApiErrorCodes.NOT_FOUND, "user not found")
        checkUserActive(user)
        return user
    }

    private fun requireProfileOverviewUser(userId: Long): UserAccountSnapshot {
        val user = requireExistingUser(userId)
        if (user.status == "DISABLED" || user.status == "LOCKED") {
            throw BusinessException(ApiErrorCodes.STATUS_INVALID, "account status invalid")
        }
        return user
    }

    private fun requireExistingUser(userId: Long): UserAccountSnapshot =
        dataGateway.query.findUserById(FindUserByIdQuery(userId))
            ?: throw BusinessException(ApiErrorCodes.NOT_FOUND, "user not found")

    private fun checkUserActive(user: UserAccountSnapshot) {
        if (user.status == "DISABLED" || user.status == "BANNED" || user.status == "LOCKED") {
            throw BusinessException(ApiErrorCodes.STATUS_INVALID, "account status invalid")
        }
    }

    private fun validateAvatarUrl(userId: Long, avatarUrl: String) {
        // Prefix check
        if (!avatarUrl.startsWith("/file/public/avatars/$userId/")) {
            throw BusinessException(ApiErrorCodes.PARAM_INVALID, "avatarUrl must start with /file/public/avatars/{userId}/")
        }
        // Resource table validation: must be READY AVATAR owned by the current user
        val resource = dataGateway.query.findResourceByUrl(
            com.meow.gateway.query.FindResourceByUrlQuery(avatarUrl),
        ) ?: throw BusinessException(ApiErrorCodes.PARAM_INVALID, "avatar resource not found")
        if (resource.resourceType != "AVATAR") {
            throw BusinessException(ApiErrorCodes.PARAM_INVALID, "resource is not an AVATAR")
        }
        if (resource.ownerType != "USER" || resource.ownerId != userId) {
            throw BusinessException(ApiErrorCodes.PARAM_INVALID, "avatar does not belong to current user")
        }
        if (resource.status != "READY") {
            throw BusinessException(ApiErrorCodes.PARAM_INVALID, "avatar resource is not READY")
        }
    }

    private fun validateProfileBackgroundUrl(userId: Long, profileBackgroundUrl: String) {
        if (!profileBackgroundUrl.startsWith("/file/public/users/$userId/background.")) {
            throw BusinessException(ApiErrorCodes.PARAM_INVALID, "profileBackgroundUrl must start with /file/public/users/{userId}/background.")
        }
        val resource = dataGateway.query.findResourceByUrl(
            FindResourceByUrlQuery(profileBackgroundUrl),
        ) ?: throw BusinessException(ApiErrorCodes.PARAM_INVALID, "profile background resource not found")
        if (resource.resourceType != "IMAGE") {
            throw BusinessException(ApiErrorCodes.PARAM_INVALID, "resource is not an IMAGE")
        }
        if (resource.ownerType != "USER" || resource.ownerId != userId) {
            throw BusinessException(ApiErrorCodes.FORBIDDEN, "profile background does not belong to current user")
        }
        if (resource.visibility != "PUBLIC") {
            throw BusinessException(ApiErrorCodes.PARAM_INVALID, "profile background resource must be PUBLIC")
        }
        if (resource.status != "READY") {
            throw BusinessException(ApiErrorCodes.RESOURCE_NOT_READY, "profile background resource is not READY")
        }
        if (resource.deletedAt != null) {
            throw BusinessException(ApiErrorCodes.PARAM_INVALID, "profile background resource is deleted")
        }
    }

    // ── DTO Mapping ──

    private fun UserAccountSnapshot.toProfileUserResponse() = ProfileDtos.ProfileUserResponse(
        id = userId, username = username, nickname = nickname, email = email,
        avatarUrl = avatarUrl, profileBackgroundUrl = profileBackgroundUrl,
        role = role, status = status, level = level,
        createdAt = createdAt?.toString(), updatedAt = updatedAt?.toString(),
    )

    private fun UserAccountSnapshot.toUserBrief() = ProfileDtos.UserBrief(
        id = userId, username = username, nickname = nickname,
        avatarUrl = avatarUrl, level = level,
    )

    private fun Tutorials.toTutorialBrief(
        users: Map<Long, UserAccountSnapshot>,
        communities: Map<Long, com.meow.content.entity.Communities>,
    ): ProfileDtos.TutorialBrief {
        val author = users[authorUserId]
        val community = communities[communityId]
        return ProfileDtos.TutorialBrief(
            id = requireNotNull(id), title = title, summary = summary,
            coverUrl = coverUrl, status = status, reviewStatus = reviewStatus,
            publishedAt = publishedAt?.toString(), updatedAt = updatedAt?.toString(),
            author = author?.toUserBrief() ?: fallbackUserBrief(authorUserId),
            community = community?.toCommunityBrief() ?: ProfileDtos.CommunityBrief(id = communityId, name = "Unknown", slug = ""),
        )
    }

    private fun com.meow.content.entity.Communities.toCommunityBrief() = ProfileDtos.CommunityBrief(
        id = requireNotNull(id), name = name, slug = slug, description = description, coverUrl = coverUrl,
    )

    // ── Batch enrichment ──

    /**
     * Batch-fetch tutorials, users, and communities referenced by items.
     */
    private fun batchTutorialContext(tutorialIds: Set<Long>): Triple<
        Map<Long, Tutorials>,
        Map<Long, UserAccountSnapshot>,
        Map<Long, com.meow.content.entity.Communities>,
        > {
        if (tutorialIds.isEmpty()) return Triple(emptyMap(), emptyMap(), emptyMap())
        val tutorials = dataGateway.query.workspaceReader.findTutorialsByIds(tutorialIds)
        val userIds = tutorials.values.map { it.authorUserId }.toSet()
        val communityIds = tutorials.values.map { it.communityId }.toSet()
        val users = dataGateway.query.findUsersByIds(FindUsersByIdsQuery(userIds))
        val communities = dataGateway.query.communityReader.listActiveByIds(communityIds.toList())
            .associateBy { requireNotNull(it.id) }
        return Triple(tutorials, users, communities)
    }

    private fun enrichLearningItems(progressList: List<UserTutorialProgress>): List<ProfileDtos.ProfileLearningItem> {
        if (progressList.isEmpty()) return emptyList()
        val tutorialIds = progressList.map { it.tutorialId }.toSet()
        val (tutorials, users, communities) = batchTutorialContext(tutorialIds)
        return progressList.map { progress ->
            val tutorial = tutorials[progress.tutorialId]
            ProfileDtos.ProfileLearningItem(
                tutorialId = progress.tutorialId,
                tutorial = tutorial?.toTutorialBrief(users, communities) ?: fallbackTutorialBrief(progress.tutorialId),
                lastPositionMs = progress.lastPositionMs,
                progressPercent = progress.progressPercent,
                currentStepIndex = progress.currentStepIndex,
                firstViewedAt = progress.firstViewedAt?.toString(),
                lastViewedAt = progress.lastViewedAt?.toString(),
                completedAt = progress.completedAt?.toString(),
                status = progress.status,
            )
        }
    }

    private fun enrichSaveItems(saves: List<Saves>): List<ProfileDtos.ProfileSaveItem> {
        if (saves.isEmpty()) return emptyList()
        val tutorialIds = saves.map { it.tutorialId }.toSet()
        val (tutorials, users, communities) = batchTutorialContext(tutorialIds)
        return saves.map { save ->
            val tutorial = tutorials[save.tutorialId]
            ProfileDtos.ProfileSaveItem(
                tutorialId = save.tutorialId,
                savedAt = save.createdAt?.toString(),
                tutorial = tutorial?.toTutorialBrief(users, communities) ?: fallbackTutorialBrief(save.tutorialId),
            )
        }
    }

    private fun enrichNoteItems(notes: List<UserNote>): List<ProfileDtos.ProfileNoteItem> {
        if (notes.isEmpty()) return emptyList()
        val tutorialIds = notes.map { it.tutorialId }.toSet()
        val (tutorials, users, communities) = batchTutorialContext(tutorialIds)
        return notes.map { note ->
            val tutorial = tutorials[note.tutorialId]
            ProfileDtos.ProfileNoteItem(
                tutorialId = note.tutorialId,
                content = note.content,
                contentType = note.contentType,
                updatedAt = note.updatedAt?.toString(),
                tutorial = tutorial?.toTutorialBrief(users, communities) ?: fallbackTutorialBrief(note.tutorialId),
            )
        }
    }

    private fun enrichHistoryItems(histories: List<WatchHistory>): List<ProfileDtos.ProfileHistoryItem> {
        if (histories.isEmpty()) return emptyList()
        val tutorialIds = histories.map { it.tutorialId }.toSet()
        val (tutorials, users, communities) = batchTutorialContext(tutorialIds)
        return histories.map { history ->
            val tutorial = tutorials[history.tutorialId]
            ProfileDtos.ProfileHistoryItem(
                tutorialId = history.tutorialId,
                positionMs = history.positionMs,
                currentStepIndex = history.currentStepIndex,
                visitedAt = history.visitedAt?.toString(),
                tutorial = tutorial?.toTutorialBrief(users, communities) ?: fallbackTutorialBrief(history.tutorialId),
            )
        }
    }

    private fun enrichLikeItems(likes: List<Likes>): List<ProfileDtos.ProfileLikeItem> {
        if (likes.isEmpty()) return emptyList()
        val tutorialIds = likes.map { it.tutorialId }.toSet()
        val (tutorials, users, communities) = batchTutorialContext(tutorialIds)
        return likes.map { like ->
            val tutorial = tutorials[like.tutorialId]
            ProfileDtos.ProfileLikeItem(
                tutorialId = like.tutorialId,
                likedAt = like.createdAt?.toString(),
                tutorial = tutorial?.toTutorialBrief(users, communities) ?: fallbackTutorialBrief(like.tutorialId),
            )
        }
    }

    private fun enrichFollowingUserItems(follows: List<UserFollows>): List<ProfileDtos.ProfileFollowUserItem> {
        if (follows.isEmpty()) return emptyList()
        val targetUserIds = follows.map { it.targetUserId }.toSet()
        val users = dataGateway.query.findUsersByIds(FindUsersByIdsQuery(targetUserIds))
        return follows.map { follow ->
            val user = users[follow.targetUserId]
            ProfileDtos.ProfileFollowUserItem(
                followedAt = follow.createdAt?.toString(),
                user = user?.toUserBrief() ?: fallbackUserBrief(follow.targetUserId),
            )
        }
    }

    private fun enrichFollowingCommunityItems(follows: List<CommunityFollows>): List<ProfileDtos.ProfileFollowCommunityItem> {
        if (follows.isEmpty()) return emptyList()
        val communityIds = follows.map { it.communityId }.toSet()
        val communityMap = dataGateway.query.communityReader.listActiveByIds(communityIds.toList())
            .associateBy { requireNotNull(it.id) }
        return follows.map { follow ->
            val c = communityMap[follow.communityId]
            ProfileDtos.ProfileFollowCommunityItem(
                followedAt = follow.createdAt?.toString(),
                community = c?.toCommunityBrief()
                    ?: ProfileDtos.CommunityBrief(id = follow.communityId, name = "Unknown", slug = ""),
            )
        }
    }

    private fun enrichSubmissionItems(tutorials: List<Tutorials>): List<ProfileDtos.ProfileSubmissionItem> {
        if (tutorials.isEmpty()) return emptyList()
        val communityIds = tutorials.map { it.communityId }.toSet()
        val communities = dataGateway.query.communityReader.listActiveByIds(communityIds.toList())
            .associateBy { requireNotNull(it.id) }
        val videoIds = tutorials.mapNotNull { it.primaryVideoId }.toSet()
        val videos = dataGateway.query.workspaceReader.findVideosByIds(videoIds)

        return tutorials.map { tutorial ->
            val tutorialId = requireNotNull(tutorial.id)
            val c = communities[tutorial.communityId]
            val video = tutorial.primaryVideoId?.let { videos[it] }
            ProfileDtos.ProfileSubmissionItem(
                id = tutorialId,
                title = tutorial.title,
                summary = tutorial.summary,
                coverUrl = tutorial.coverUrl,
                status = tutorial.status,
                reviewStatus = tutorial.reviewStatus,
                rejectedReason = tutorial.rejectedReason,
                publishedAt = tutorial.publishedAt?.toString(),
                createdAt = tutorial.createdAt?.toString(),
                updatedAt = tutorial.updatedAt?.toString(),
                community = c?.toCommunityBrief()
                    ?: ProfileDtos.CommunityBrief(id = tutorial.communityId, name = "Unknown", slug = ""),
                primaryVideo = video?.let {
                    ProfileDtos.PrimaryVideoBrief(
                        id = requireNotNull(it.id),
                        status = it.status,
                        playbackType = it.playbackType,
                        durationMs = it.durationMs,
                    )
                },
            )
        }
    }

    private fun enrichPublicTutorialItems(tutorials: List<Tutorials>): List<ProfileDtos.PublicTutorialItem> {
        if (tutorials.isEmpty()) return emptyList()
        val userIds = tutorials.map { it.authorUserId }.toSet()
        val communityIds = tutorials.map { it.communityId }.toSet()
        val users = dataGateway.query.findUsersByIds(FindUsersByIdsQuery(userIds))
        val communities = dataGateway.query.communityReader.listActiveByIds(communityIds.toList())
            .associateBy { requireNotNull(it.id) }

        return tutorials.map { tutorial ->
            val author = users[tutorial.authorUserId]
            val community = communities[tutorial.communityId]
            ProfileDtos.PublicTutorialItem(
                id = requireNotNull(tutorial.id),
                title = tutorial.title,
                summary = tutorial.summary,
                coverUrl = tutorial.coverUrl,
                publishedAt = tutorial.publishedAt?.toString(),
                updatedAt = tutorial.updatedAt?.toString(),
                author = author?.toUserBrief() ?: fallbackUserBrief(tutorial.authorUserId),
                community = community?.toCommunityBrief()
                    ?: ProfileDtos.CommunityBrief(id = tutorial.communityId, name = "Unknown", slug = ""),
            )
        }
    }

    // ── Page helper ──

    private fun <T, R> toPageResponse(result: PageResult<T>, items: List<R>): ProfileDtos.PageResponse<R> =
        ProfileDtos.PageResponse(
            items = items,
            page = result.page,
            size = result.size,
            total = result.total,
            hasNext = result.page.toLong() * result.size < result.total,
        )

    // ── Fallbacks ──

    private fun fallbackTutorialBrief(tutorialId: Long) = ProfileDtos.TutorialBrief(
        id = tutorialId, title = "Unknown", summary = null, coverUrl = null,
        status = "UNKNOWN", reviewStatus = "UNKNOWN", publishedAt = null, updatedAt = null,
        author = fallbackUserBrief(0),
        community = ProfileDtos.CommunityBrief(id = 0, name = "Unknown", slug = ""),
    )

    private fun fallbackUserBrief(userId: Long) = ProfileDtos.UserBrief(
        id = userId, username = "unknown", nickname = "Unknown", avatarUrl = null, level = 0,
    )
}
