package com.meow.profile.service

import com.meow.profile.dto.ProfileDtos

interface ProfileService {
    fun getProfileOverview(): ProfileDtos.ProfileOverviewResponse

    fun updateProfile(request: ProfileDtos.UpdateProfileRequest): ProfileDtos.ProfileUserResponse

    fun changePassword(request: ProfileDtos.ChangePasswordRequest)

    fun disableAccount(request: ProfileDtos.DisableAccountRequest)

    fun listLearning(
        page: Int,
        size: Int,
        status: String?,
        sort: String?,
        keyword: String?,
    ): ProfileDtos.PageResponse<ProfileDtos.ProfileLearningItem>

    fun deleteLearning(tutorialId: Long)

    fun batchDeleteLearning(request: ProfileDtos.BatchDeleteLearningRequest): ProfileDtos.BatchDeleteResult

    fun clearLearning(): ProfileDtos.BatchDeleteResult

    fun listNotes(
        page: Int,
        size: Int,
        keyword: String?,
    ): ProfileDtos.PageResponse<ProfileDtos.ProfileNoteItem>

    fun deleteNote(tutorialId: Long)

    fun batchDeleteNotes(request: ProfileDtos.BatchDeleteNotesRequest): ProfileDtos.BatchDeleteResult

    fun clearNotes(): ProfileDtos.BatchDeleteResult

    fun listHistory(
        page: Int,
        size: Int,
        keyword: String?,
    ): ProfileDtos.PageResponse<ProfileDtos.ProfileHistoryItem>

    fun deleteHistory(tutorialId: Long)

    fun batchDeleteHistory(request: ProfileDtos.BatchDeleteHistoryRequest): ProfileDtos.BatchDeleteResult

    fun clearHistory(): ProfileDtos.BatchDeleteResult

    fun listSaves(
        page: Int,
        size: Int,
        sort: String?,
        keyword: String?,
    ): ProfileDtos.PageResponse<ProfileDtos.ProfileSaveItem>

    fun listLikes(
        page: Int,
        size: Int,
        keyword: String?,
    ): ProfileDtos.PageResponse<ProfileDtos.ProfileLikeItem>

    fun listFollowingUsers(
        page: Int,
        size: Int,
    ): ProfileDtos.PageResponse<ProfileDtos.ProfileFollowUserItem>

    fun listFollowingCommunities(
        page: Int,
        size: Int,
    ): ProfileDtos.PageResponse<ProfileDtos.ProfileFollowCommunityItem>

    fun listSubmissions(
        page: Int,
        size: Int,
        status: String?,
        reviewStatus: String?,
        sort: String?,
        keyword: String?,
    ): ProfileDtos.PageResponse<ProfileDtos.ProfileSubmissionItem>

    fun getPublicProfile(userId: Long): ProfileDtos.PublicProfileResponse

    fun listPublicTutorials(
        userId: Long,
        page: Int,
        size: Int,
        sort: String?,
        keyword: String?,
    ): ProfileDtos.PageResponse<ProfileDtos.PublicTutorialItem>

    fun followUser(userId: Long): ProfileDtos.FollowStateResponse

    fun unfollowUser(userId: Long): ProfileDtos.FollowStateResponse
}
