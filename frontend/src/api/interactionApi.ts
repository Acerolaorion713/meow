import { shouldUseRealApi } from '@/api/env'
import {
    followCanvasAuthor,
    likeCanvasTutorial,
    saveCanvasTutorial,
    unfollowCanvasAuthor,
    unlikeCanvasTutorial,
    unsaveCanvasTutorial,
} from '@/api/canvas/canvasApi'
import { setMockTutorialLike, setMockTutorialSave, setMockUserFollow } from '@/api/mock/mockInteractionApi'

export const interactionApi = {
    setTutorialLike(tutorialId: string | number, liked: boolean) {
        if (!shouldUseRealApi('tutorialLike')) return setMockTutorialLike(tutorialId, liked)
        return liked ? likeCanvasTutorial(tutorialId) : unlikeCanvasTutorial(tutorialId)
    },
    setTutorialSave(tutorialId: string | number, saved: boolean) {
        if (!shouldUseRealApi('tutorialSave')) return setMockTutorialSave(tutorialId, saved)
        return saved ? saveCanvasTutorial(tutorialId) : unsaveCanvasTutorial(tutorialId)
    },
    setUserFollow(userId: string | number, followed: boolean) {
        if (!shouldUseRealApi('userFollow')) return setMockUserFollow(userId, followed)
        return followed ? followCanvasAuthor(userId) : unfollowCanvasAuthor(userId)
    },
}
