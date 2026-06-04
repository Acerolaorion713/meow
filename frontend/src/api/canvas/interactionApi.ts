import { canvasRepository } from './canvasRepositoryApi'

export const interactionApi = {
    likeTutorial(tutorialId: string | number) {
        return canvasRepository.likeTutorial(tutorialId)
    },
    unlikeTutorial(tutorialId: string | number) {
        return canvasRepository.unlikeTutorial(tutorialId)
    },
    saveTutorial(tutorialId: string | number) {
        return canvasRepository.saveTutorial(tutorialId)
    },
    unsaveTutorial(tutorialId: string | number) {
        return canvasRepository.unsaveTutorial(tutorialId)
    },
    followUser(userId: string | number) {
        return canvasRepository.followUser(userId)
    },
    unfollowUser(userId: string | number) {
        return canvasRepository.unfollowUser(userId)
    },
}
