import { profileMockRepository } from '@/api/mock/profileMockRepository'

export const userMockRepository = {
    getPublicUser(userId: string | number) {
        return profileMockRepository.getPublicUser(userId)
    },
    getPublicUserTutorials(userId: string | number, params = {}) {
        return profileMockRepository.getPublicUserTutorials(userId, params)
    },
    followUser(userId: string | number) {
        return profileMockRepository.followUser(userId)
    },
    unfollowUser(userId: string | number) {
        return profileMockRepository.unfollowUser(userId)
    },
}
