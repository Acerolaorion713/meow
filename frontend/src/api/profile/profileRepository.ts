import { canvasRepository } from '@/api/canvas'
import { resourceRepository } from '@/api/resource'
import { userRepository } from './usersApi'
import * as profileApiRepository from './profileApi'
import {
    adaptProfileFollowingCommunitiesPage,
    adaptProfileFollowingUsersPage,
    adaptProfileHeader,
    adaptProfileLearningPage,
    adaptProfileLikesPage,
    adaptProfileNotesPage,
    adaptProfileSavesPage,
    adaptProfileSubmissionsPage,
    adaptPublicUserProfile,
    adaptPublicUserTutorialsPage,
} from './profileAdapter'
import type {
    ChangePasswordInput,
    DeactivateAccountInput,
    PageQuery,
    ProfileHeaderViewModel,
    ProfileLearningPageViewModel,
    ProfileLearningQuery,
    ProfileLikesPageViewModel,
    ProfileNotesPageViewModel,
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
import type { ResourceDTO } from '@/types/resource'

export async function getProfileHeader(): Promise<ProfileHeaderViewModel> {
    return adaptProfileHeader(await profileApiRepository.getProfile())
}

export async function updateProfile(input: UpdateProfileInput): Promise<ProfileHeaderViewModel> {
    await profileApiRepository.updateProfile(input)
    return getProfileHeader()
}

export function changePassword(input: ChangePasswordInput): Promise<void> {
    return profileApiRepository.changePassword(input)
}

export function deactivateAccount(input: DeactivateAccountInput): Promise<void> {
    return profileApiRepository.deactivateAccount(input)
}

export async function uploadProfileAvatar(userId: number, file: File): Promise<ResourceDTO> {
    return resourceRepository.uploadResource(file, {
        resourceType: 'AVATAR',
        ownerType: 'USER',
        ownerId: userId,
        purpose: 'upload_avatar',
    })
}

export async function uploadProfileBackground(userId: number, file: File): Promise<ResourceDTO> {
    return resourceRepository.uploadResource(file, {
        resourceType: 'IMAGE',
        ownerType: 'USER',
        ownerId: userId,
        purpose: 'upload_profile_background',
    })
}

export async function getProfileLearning(params: ProfileLearningQuery = {}): Promise<ProfileLearningPageViewModel> {
    return adaptProfileLearningPage(await profileApiRepository.getProfileLearning(params))
}

export function deleteProfileLearning(tutorialId: string | number): Promise<void> {
    return profileApiRepository.deleteProfileLearning(tutorialId)
}

export function batchDeleteProfileLearning(tutorialIds: (string | number)[]): Promise<{ deletedCount: number }> {
    return profileApiRepository.batchDeleteProfileLearning(tutorialIds)
}

export function clearProfileLearning(): Promise<{ deletedCount: number }> {
    return profileApiRepository.clearProfileLearning()
}

export async function getProfileNotes(params: PageQuery = {}): Promise<ProfileNotesPageViewModel> {
    return adaptProfileNotesPage(await profileApiRepository.getProfileNotes(params))
}

export function deleteProfileNote(tutorialId: string | number): Promise<void> {
    return profileApiRepository.deleteProfileNote(tutorialId)
}

export function batchDeleteProfileNotes(tutorialIds: (string | number)[]): Promise<{ deletedCount: number }> {
    return profileApiRepository.batchDeleteProfileNotes(tutorialIds)
}

export function clearProfileNotes(): Promise<{ deletedCount: number }> {
    return profileApiRepository.clearProfileNotes()
}

export async function getProfileSaves(params: ProfileSavesQuery = {}): Promise<ProfileSavesPageViewModel> {
    return adaptProfileSavesPage(await profileApiRepository.getProfileSaves(params))
}

export async function unsaveProfileTutorial(tutorialId: string | number): Promise<{ saved: false; saveCount: number }> {
    const result = await canvasRepository.unsaveTutorial(tutorialId)
    return {
        saved: false,
        saveCount: result.saveCount,
    }
}

export async function getProfileLikes(params: PageQuery = {}): Promise<ProfileLikesPageViewModel> {
    return adaptProfileLikesPage(await profileApiRepository.getProfileLikes(params))
}

export async function unlikeProfileTutorial(tutorialId: string | number): Promise<{ liked: false; likeCount: number }> {
    const result = await canvasRepository.unlikeTutorial(tutorialId)
    return {
        liked: false,
        likeCount: result.likeCount,
    }
}

export async function getProfileFollowingUsers(
    params: { page?: number; size?: number } = {},
): Promise<ProfileFollowingUsersPageViewModel> {
    return adaptProfileFollowingUsersPage(await profileApiRepository.getProfileFollowingUsers(params))
}

export async function unfollowProfileUser(userId: string | number): Promise<{ followed: false; followerCount: number }> {
    const result = await canvasRepository.unfollowUser(userId)
    return {
        followed: false,
        followerCount: result.followerCount,
    }
}

export async function getProfileFollowingCommunities(
    params: { page?: number; size?: number } = {},
): Promise<ProfileFollowingCommunitiesPageViewModel> {
    return adaptProfileFollowingCommunitiesPage(await profileApiRepository.getProfileFollowingCommunities(params))
}

export async function getProfileSubmissions(params: ProfileSubmissionsQuery = {}): Promise<ProfileSubmissionsPageViewModel> {
    return adaptProfileSubmissionsPage(await profileApiRepository.getProfileSubmissions(params))
}

export async function getPublicUser(userId: string | number): Promise<PublicProfileHeaderViewModel> {
    return adaptPublicUserProfile(await userRepository.getPublicUser(userId))
}

export async function getPublicUserTutorials(
    userId: string | number,
    params: PublicUserTutorialsQuery = {},
): Promise<PublicUserTutorialsPageViewModel> {
    return adaptPublicUserTutorialsPage(await userRepository.getPublicUserTutorials(userId, params))
}

export async function followPublicUser(userId: string | number): Promise<{ followed: true; followerCount: number }> {
    return userRepository.followUser(userId)
}

export async function unfollowPublicUser(userId: string | number): Promise<{ followed: false; followerCount: number }> {
    return userRepository.unfollowUser(userId)
}
