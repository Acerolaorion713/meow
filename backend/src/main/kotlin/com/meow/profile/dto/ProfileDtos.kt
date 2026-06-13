package com.meow.profile.dto

data class ProfileDtos(
    val placeholder: String = "profile",
) {
    data class ProfileOverviewResponse(
        val user: ProfileUserResponse,
        val stats: ProfileStatsResponse,
    )

    data class ProfileUserResponse(
        val id: Long,
        val username: String,
        val nickname: String,
        val email: String,
        val avatarUrl: String?,
        val profileBackgroundUrl: String?,
        val role: String,
        val status: String,
        val level: Int,
        val createdAt: String?,
        val updatedAt: String?,
    )

    data class ProfileStatsResponse(
        val learningCount: Long,
        val completedLearningCount: Long,
        val savedTutorialCount: Long,
        val likedTutorialCount: Long,
        val followingUserCount: Long,
        val followingCommunityCount: Long,
        val submissionCount: Long,
    )

    data class PublicProfileResponse(
        val user: PublicUserResponse,
        val stats: PublicUserStatsResponse,
        val viewerState: ViewerStateResponse,
        val adminState: UserAdminStateResponse? = null,
    )

    data class PublicUserResponse(
        val id: Long,
        val username: String,
        val nickname: String,
        val avatarUrl: String?,
        val profileBackgroundUrl: String?,
        val level: Int,
        val createdAt: String?,
    )

    data class PublicUserStatsResponse(
        val publishedTutorialCount: Long,
        val followerCount: Long,
        val followingUserCount: Long,
        val followingCommunityCount: Long,
    )

    data class ViewerStateResponse(
        val authenticated: Boolean,
        val self: Boolean,
        val followed: Boolean,
    )

    data class UserAdminStateResponse(
        val status: String,
        val canBan: Boolean,
        val canUnban: Boolean,
    )

    data class UpdateProfileRequest(
        val nickname: String? = null,
        val avatarUrl: String? = null,
        val profileBackgroundUrl: String? = null,
        val clearAvatar: Boolean = false,
        val clearProfileBackground: Boolean = false,
    )

    data class ChangePasswordRequest(
        val currentPassword: String,
        val newPassword: String,
    )

    data class DisableAccountRequest(
        val password: String,
        val confirmText: String,
    )

    data class BatchDeleteLearningRequest(
        val tutorialIds: List<Long> = emptyList(),
    )

    data class BatchDeleteHistoryRequest(
        val tutorialIds: List<Long> = emptyList(),
    )

    data class BatchDeleteNotesRequest(
        val tutorialIds: List<Long> = emptyList(),
    )

    data class BatchDeleteResult(
        val deletedCount: Long,
    )

    data class ProfileLearningItem(
        val tutorialId: Long,
        val tutorial: TutorialBrief,
        val lastPositionMs: Long,
        val progressPercent: Double,
        val currentStepIndex: Int?,
        val firstViewedAt: String?,
        val lastViewedAt: String?,
        val completedAt: String?,
        val status: String,
    )

    data class ProfileSaveItem(
        val tutorialId: Long,
        val savedAt: String?,
        val tutorial: TutorialBrief,
    )

    data class ProfileNoteItem(
        val tutorialId: Long,
        val content: String,
        val contentType: String,
        val updatedAt: String?,
        val tutorial: TutorialBrief,
    )

    data class ProfileHistoryItem(
        val tutorialId: Long,
        val positionMs: Long,
        val currentStepIndex: Int?,
        val visitedAt: String?,
        val tutorial: TutorialBrief,
    )

    data class ProfileLikeItem(
        val tutorialId: Long,
        val likedAt: String?,
        val tutorial: TutorialBrief,
    )

    data class ProfileFollowUserItem(
        val followedAt: String?,
        val user: UserBrief,
    )

    data class ProfileFollowCommunityItem(
        val followedAt: String?,
        val community: CommunityBrief,
    )

    data class ProfileSubmissionItem(
        val id: Long,
        val title: String,
        val summary: String?,
        val coverUrl: String?,
        val status: String,
        val reviewStatus: String,
        val rejectedReason: String?,
        val publishedAt: String?,
        val createdAt: String?,
        val updatedAt: String?,
        val community: CommunityBrief,
        val primaryVideo: PrimaryVideoBrief?,
    )

    data class PublicTutorialItem(
        val id: Long,
        val title: String,
        val summary: String?,
        val coverUrl: String?,
        val publishedAt: String?,
        val updatedAt: String?,
        val author: UserBrief,
        val community: CommunityBrief,
    )

    data class FollowStateResponse(
        val followed: Boolean,
        val followerCount: Long,
    )

    data class TutorialBrief(
        val id: Long,
        val title: String,
        val summary: String?,
        val coverUrl: String?,
        val status: String,
        val reviewStatus: String,
        val publishedAt: String?,
        val updatedAt: String?,
        val author: UserBrief,
        val community: CommunityBrief,
    )

    data class UserBrief(
        val id: Long,
        val username: String,
        val nickname: String,
        val avatarUrl: String?,
        val level: Int,
    )

    data class CommunityBrief(
        val id: Long,
        val name: String,
        val slug: String,
        val description: String? = null,
        val coverUrl: String? = null,
    )

    data class PrimaryVideoBrief(
        val id: Long,
        val status: String,
        val playbackType: String?,
        val durationMs: Long?,
    )

    data class PageResponse<T>(
        val items: List<T>,
        val page: Int,
        val size: Int,
        val total: Long,
        val hasNext: Boolean,
    )
}
