import { mockDelay } from '@/api/mock/mockDelay'
import { mockStore } from '@/api/mock/mockStore'
import type { CanvasCommentItem, CanvasCommentPage, CanvasProgressDTO, CanvasWorkspaceViewModel } from '@/types/canvas'

export const canvasMockRepository = {
    getWorkspace(_tutorialId: string | number): Promise<CanvasWorkspaceViewModel> {
        return mockDelay(mockStore.getWorkspace())
    },
    updateProgress(tutorialId: string | number, payload: CanvasProgressDTO): Promise<CanvasProgressDTO> {
        return mockDelay(mockStore.updateProgress(tutorialId, payload))
    },
    getComments(_tutorialId: string | number, page = 1, size = 20): Promise<CanvasCommentPage> {
        return mockDelay(mockStore.getComments(page, size))
    },
    createComment(tutorialId: string | number, input: { content: string }): Promise<CanvasCommentItem> {
        return mockDelay(mockStore.createComment(tutorialId, input.content))
    },
    likeTutorial(_tutorialId: string | number) {
        const result = mockStore.toggleTutorialState('liked', true)
        return mockDelay({ tutorialId: result.tutorialId, liked: true as const, likeCount: result.likeCount ?? 0 })
    },
    unlikeTutorial(_tutorialId: string | number) {
        const result = mockStore.toggleTutorialState('liked', false)
        return mockDelay({ tutorialId: result.tutorialId, liked: false as const, likeCount: result.likeCount ?? 0 })
    },
    saveTutorial(_tutorialId: string | number) {
        const result = mockStore.toggleTutorialState('saved', true)
        return mockDelay({ tutorialId: result.tutorialId, saved: true as const, saveCount: result.saveCount ?? 0 })
    },
    unsaveTutorial(_tutorialId: string | number) {
        const result = mockStore.toggleTutorialState('saved', false)
        return mockDelay({ tutorialId: result.tutorialId, saved: false as const, saveCount: result.saveCount ?? 0 })
    },
    followUser(userId: string | number) {
        const result = mockStore.toggleUserFollow(userId, true)
        return mockDelay({ userId: result.userId, followed: true as const, followerCount: result.followerCount })
    },
    unfollowUser(userId: string | number) {
        const result = mockStore.toggleUserFollow(userId, false)
        return mockDelay({ userId: result.userId, followed: false as const, followerCount: result.followerCount })
    },
}
