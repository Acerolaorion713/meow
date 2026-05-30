import { interactionApi } from '@/api/interactionApi'
import {
    adaptProfileFollowingCommunitiesPage,
    adaptProfileFollowingUsersPage,
    adaptProfileHeader,
    adaptProfileLearningPage,
    adaptProfileLikesPage,
    adaptProfileSavesPage,
    adaptProfileSubmissionsPage,
    adaptPublicUserProfile,
    adaptPublicUserTutorialsPage,
} from '@/api/profile/profileAdapter'
import * as profileApi from '@/api/profile/profileApi'
import { resourceApi } from '@/api/resourceApi'
import type {
    ChangePasswordInput,
    DeactivateAccountInput,
    PageQuery,
    ProfileHeaderViewModel,
    ProfileLearningPageViewModel,
    ProfileLearningQuery,
    ProfileLikesPageViewModel,
    ProfileFollowingCommunitiesPageViewModel,
    ProfileFollowingUsersPageViewModel,
    ProfileSavesPageViewModel,
    ProfileSavesQuery,
    ProfileSubmissionsPageViewModel,
    ProfileSubmissionsQuery,
    PublicProfileHeaderViewModel,
    PublicUserTutorialsPageViewModel,
    PublicUserTutorialsQuery,
    UpdateProfileInput,
} from '@/types/profile'

export async function getProfileHeader(): Promise<ProfileHeaderViewModel> {
    return adaptProfileHeader(await profileApi.getProfile())
}

export async function updateProfile(input: UpdateProfileInput): Promise<ProfileHeaderViewModel> {
    await profileApi.updateProfile(input)
    return getProfileHeader()
}

export function changePassword(input: ChangePasswordInput): Promise<void> {
    return profileApi.changePassword(input)
}

export function deactivateAccount(input: DeactivateAccountInput): Promise<void> {
    return profileApi.deactivateAccount(input)
}

export async function uploadProfileAvatar(userId: number, file: File): Promise<ProfileHeaderViewModel> {
    await resourceApi.uploadResource(file, {
        resourceType: 'AVATAR',
        ownerType: 'USER',
        ownerId: userId,
        purpose: 'upload_avatar',
    })
    return getProfileHeader()
}

export async function clearProfileAvatar(): Promise<ProfileHeaderViewModel> {
    await profileApi.updateProfile({ avatarUrl: null })
    return getProfileHeader()
}

export async function getProfileLearning(params: ProfileLearningQuery = {}): Promise<ProfileLearningPageViewModel> {
    return adaptProfileLearningPage(await profileApi.getProfileLearning(params))
}

export function deleteProfileLearning(tutorialId: string | number): Promise<void> {
    return profileApi.deleteProfileLearning(tutorialId)
}

export function batchDeleteProfileLearning(tutorialIds: Array<string | number>): Promise<{ deletedCount: number }> {
    return profileApi.batchDeleteProfileLearning(tutorialIds)
}

export function clearProfileLearning(): Promise<{ deletedCount: number }> {
    return profileApi.clearProfileLearning()
}

export async function getProfileSaves(params: ProfileSavesQuery = {}): Promise<ProfileSavesPageViewModel> {
    return adaptProfileSavesPage(await profileApi.getProfileSaves(params))
}

export async function unsaveProfileTutorial(tutorialId: string | number): Promise<{ saved: false; saveCount: number }> {
    const result = await interactionApi.unsaveTutorial(tutorialId)
    return {
        saved: result.saved,
        saveCount: result.saveCount,
    }
}

export async function getProfileLikes(params: PageQuery = {}): Promise<ProfileLikesPageViewModel> {
    return adaptProfileLikesPage(await profileApi.getProfileLikes(params))
}

export async function unlikeProfileTutorial(tutorialId: string | number): Promise<{ liked: false; likeCount: number }> {
    const result = await interactionApi.unlikeTutorial(tutorialId)
    return {
        liked: result.liked,
        likeCount: result.likeCount,
    }
}

export async function getProfileFollowingUsers(
    params: { page?: number; size?: number } = {},
): Promise<ProfileFollowingUsersPageViewModel> {
    return adaptProfileFollowingUsersPage(await profileApi.getProfileFollowingUsers(params))
}

export async function unfollowProfileUser(userId: string | number): Promise<{ followed: false; followerCount: number }> {
    const result = await interactionApi.unfollowUser(userId)
    return {
        followed: result.followed,
        followerCount: result.followerCount,
    }
}

export async function getProfileFollowingCommunities(
    params: { page?: number; size?: number } = {},
): Promise<ProfileFollowingCommunitiesPageViewModel> {
    return adaptProfileFollowingCommunitiesPage(await profileApi.getProfileFollowingCommunities(params))
}

export async function getProfileSubmissions(params: ProfileSubmissionsQuery = {}): Promise<ProfileSubmissionsPageViewModel> {
    return adaptProfileSubmissionsPage(await profileApi.getProfileSubmissions(params))
}

export async function getPublicUser(userId: string | number): Promise<PublicProfileHeaderViewModel> {
    return adaptPublicUserProfile(await profileApi.getPublicUser(userId))
}

export async function getPublicUserTutorials(
    userId: string | number,
    params: PublicUserTutorialsQuery = {},
): Promise<PublicUserTutorialsPageViewModel> {
    return adaptPublicUserTutorialsPage(await profileApi.getPublicUserTutorials(userId, params))
}

export async function followPublicUser(userId: string | number): Promise<{ followed: true; followerCount: number }> {
    return profileApi.followUser(userId)
}

export async function unfollowPublicUser(userId: string | number): Promise<{ followed: false; followerCount: number }> {
    return profileApi.unfollowUser(userId)
}
