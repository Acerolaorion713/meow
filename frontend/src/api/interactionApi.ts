import {
    followRealUser,
    likeRealTutorial,
    saveRealTutorial,
    unfollowRealUser,
    unlikeRealTutorial,
    unsaveRealTutorial,
} from '@/api/real/interactionRealApi'

export const interactionApi = {
    likeTutorial(tutorialId: string | number) {
        return likeRealTutorial(tutorialId)
    },
    unlikeTutorial(tutorialId: string | number) {
        return unlikeRealTutorial(tutorialId)
    },
    saveTutorial(tutorialId: string | number) {
        return saveRealTutorial(tutorialId)
    },
    unsaveTutorial(tutorialId: string | number) {
        return unsaveRealTutorial(tutorialId)
    },
    followUser(userId: string | number) {
        return followRealUser(userId)
    },
    unfollowUser(userId: string | number) {
        return unfollowRealUser(userId)
    },
}
