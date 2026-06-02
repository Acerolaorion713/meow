import { mockDelay } from '@/api/mock/mockDelay'
import { mockStore } from '@/api/mock/mockStore'
import type {
    ChangePasswordInput,
    DeactivateAccountInput,
    PageResultDTO,
    ProfileFollowingCommunityDTO,
    ProfileFollowingUserDTO,
    ProfileLearningDTO,
    ProfileLikeDTO,
    ProfileResponseDTO,
    ProfileSaveDTO,
    ProfileSubmissionDTO,
    PublicUserProfileResponseDTO,
    PublishedTutorialBriefDTO,
    UpdateProfileInput,
} from '@/types/profile'

export const profileMockRepository = {
    getProfile(): Promise<ProfileResponseDTO> {
        return mockDelay(mockStore.getProfile())
    },
    updateProfile(input: UpdateProfileInput): Promise<ProfileResponseDTO['user']> {
        return mockDelay(mockStore.updateProfile(input))
    },
    changePassword(_input: ChangePasswordInput): Promise<void> {
        return mockDelay(undefined)
    },
    deactivateAccount(_input: DeactivateAccountInput): Promise<void> {
        return mockDelay(undefined)
    },
    getProfileLearning(): Promise<PageResultDTO<ProfileLearningDTO>> {
        return mockDelay(mockStore.getProfileLearning())
    },
    deleteProfileLearning(_tutorialId: string | number): Promise<void> {
        return mockDelay(undefined)
    },
    batchDeleteProfileLearning(tutorialIds: (string | number)[]): Promise<{ deletedCount: number }> {
        return mockDelay({ deletedCount: tutorialIds.length })
    },
    clearProfileLearning(): Promise<{ deletedCount: number }> {
        return mockDelay({ deletedCount: mockStore.getProfileLearning().total })
    },
    getProfileSaves(): Promise<PageResultDTO<ProfileSaveDTO>> {
        return mockDelay(mockStore.getProfileSaves())
    },
    getProfileLikes(): Promise<PageResultDTO<ProfileLikeDTO>> {
        return mockDelay(mockStore.getProfileLikes())
    },
    getProfileFollowingUsers(): Promise<PageResultDTO<ProfileFollowingUserDTO>> {
        return mockDelay(mockStore.getProfileFollowingUsers())
    },
    getProfileFollowingCommunities(): Promise<PageResultDTO<ProfileFollowingCommunityDTO>> {
        return mockDelay(mockStore.getProfileFollowingCommunities())
    },
    getProfileSubmissions(): Promise<PageResultDTO<ProfileSubmissionDTO>> {
        return mockDelay(mockStore.getProfileSubmissions())
    },
    getPublicUser(userId: string | number): Promise<PublicUserProfileResponseDTO> {
        return mockDelay(mockStore.getPublicUser(userId))
    },
    getPublicUserTutorials(_userId?: string | number, _params: unknown = {}): Promise<PageResultDTO<PublishedTutorialBriefDTO>> {
        return mockDelay(mockStore.getPublicUserTutorials())
    },
    followUser(userId: string | number): Promise<{ followed: true; followerCount: number }> {
        return mockDelay(mockStore.toggleUserFollow(userId, true) as { followed: true; followerCount: number })
    },
    unfollowUser(userId: string | number): Promise<{ followed: false; followerCount: number }> {
        return mockDelay(mockStore.toggleUserFollow(userId, false) as { followed: false; followerCount: number })
    },
}
