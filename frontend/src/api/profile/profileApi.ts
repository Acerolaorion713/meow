import { request, requestVoid } from '@/utils/api'
import type {
    ChangePasswordInput,
    DeactivateAccountInput,
    PageResultDTO,
    ProfileFollowingCommunityDTO,
    ProfileFollowingUserDTO,
    ProfileLearningDTO,
    ProfileLearningQuery,
    ProfileLikeDTO,
    ProfileNoteDTO,
    ProfileResponseDTO,
    ProfileSaveDTO,
    ProfileSavesQuery,
    ProfileSubmissionDTO,
    ProfileSubmissionsQuery,
    PublicTutorialSort,
    PublicUserProfileResponseDTO,
    PublicUserTutorialsQuery,
    PublishedTutorialBriefDTO,
    UpdateProfileInput,
} from '@/types/profile'

export function getProfile(): Promise<ProfileResponseDTO> {
    return request<ProfileResponseDTO>('/api/profile')
}

export function updateProfile(input: UpdateProfileInput): Promise<ProfileResponseDTO['user']> {
    return request<ProfileResponseDTO['user']>('/api/profile', {
        method: 'PATCH',
        data: input,
    })
}

export function changePassword(input: ChangePasswordInput): Promise<void> {
    return requestVoid('/api/profile/password', {
        method: 'PATCH',
        data: input,
    })
}

export function deactivateAccount(input: DeactivateAccountInput): Promise<void> {
    return requestVoid('/api/profile/account', {
        method: 'DELETE',
        data: input,
    })
}

export function getProfileLearning(params: ProfileLearningQuery = {}): Promise<PageResultDTO<ProfileLearningDTO>> {
    return request<PageResultDTO<ProfileLearningDTO>>('/api/profile/learning', { params })
}

export function deleteProfileLearning(tutorialId: string | number): Promise<void> {
    return requestVoid(`/api/profile/learning/tutorials/${String(tutorialId)}`, {
        method: 'DELETE',
    })
}

export function batchDeleteProfileLearning(tutorialIds: (string | number)[]): Promise<{ deletedCount: number }> {
    return request<{ deletedCount: number }>('/api/profile/learning/batch-delete', {
        method: 'POST',
        data: {
            tutorialIds,
        },
    })
}

export function clearProfileLearning(): Promise<{ deletedCount: number }> {
    return request<{ deletedCount: number }>('/api/profile/learning', {
        method: 'DELETE',
    })
}

export function getProfileSaves(params: ProfileSavesQuery = {}): Promise<PageResultDTO<ProfileSaveDTO>> {
    return request<PageResultDTO<ProfileSaveDTO>>('/api/profile/saves', { params })
}

export function getProfileNotes(params: { page?: number; size?: number; keyword?: string } = {}): Promise<PageResultDTO<ProfileNoteDTO>> {
    return request<PageResultDTO<ProfileNoteDTO>>('/api/profile/notes', { params })
}

export function deleteProfileNote(tutorialId: string | number): Promise<void> {
    return requestVoid(`/api/profile/notes/tutorials/${String(tutorialId)}`, {
        method: 'DELETE',
    })
}

export function batchDeleteProfileNotes(tutorialIds: (string | number)[]): Promise<{ deletedCount: number }> {
    return request<{ deletedCount: number }>('/api/profile/notes/batch-delete', {
        method: 'POST',
        data: {
            tutorialIds,
        },
    })
}

export function clearProfileNotes(): Promise<{ deletedCount: number }> {
    return request<{ deletedCount: number }>('/api/profile/notes', {
        method: 'DELETE',
    })
}

export function getProfileLikes(params: { page?: number; size?: number; keyword?: string } = {}): Promise<PageResultDTO<ProfileLikeDTO>> {
    return request<PageResultDTO<ProfileLikeDTO>>('/api/profile/likes', { params })
}

export function getProfileFollowingUsers(params: { page?: number; size?: number } = {}): Promise<PageResultDTO<ProfileFollowingUserDTO>> {
    return request<PageResultDTO<ProfileFollowingUserDTO>>('/api/profile/following/users', { params })
}

export function getProfileFollowingCommunities(
    params: { page?: number; size?: number } = {},
): Promise<PageResultDTO<ProfileFollowingCommunityDTO>> {
    return request<PageResultDTO<ProfileFollowingCommunityDTO>>('/api/profile/following/communities', { params })
}

export function getProfileSubmissions(params: ProfileSubmissionsQuery = {}): Promise<PageResultDTO<ProfileSubmissionDTO>> {
    return request<PageResultDTO<ProfileSubmissionDTO>>('/api/profile/submissions', { params })
}

export function getPublicUser(userId: string | number): Promise<PublicUserProfileResponseDTO> {
    return request<PublicUserProfileResponseDTO>(`/api/users/${String(userId)}`, {
        optionalAuth: true,
    })
}

export function getPublicUserTutorials(
    userId: string | number,
    params: PublicUserTutorialsQuery = { sort: 'PUBLISHED_DESC' as PublicTutorialSort },
): Promise<PageResultDTO<PublishedTutorialBriefDTO>> {
    return request<PageResultDTO<PublishedTutorialBriefDTO>>(`/api/users/${String(userId)}/tutorials`, {
        params,
        optionalAuth: true,
    })
}

export function followUser(userId: string | number): Promise<{ followed: true; followerCount: number }> {
    return request<{ followed: true; followerCount: number }>(`/api/users/${String(userId)}/follow`, {
        method: 'POST',
    })
}

export function unfollowUser(userId: string | number): Promise<{ followed: false; followerCount: number }> {
    return request<{ followed: false; followerCount: number }>(`/api/users/${String(userId)}/follow`, {
        method: 'DELETE',
    })
}
