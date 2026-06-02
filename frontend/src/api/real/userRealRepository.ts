import * as profileApi from '@/api/profile/profileApi'

export const userRealRepository = {
    getPublicUser: profileApi.getPublicUser,
    getPublicUserTutorials: profileApi.getPublicUserTutorials,
    followUser: profileApi.followUser,
    unfollowUser: profileApi.unfollowUser,
}
