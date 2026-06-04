import { canvasRepository } from './canvasRepositoryApi'
import type { CanvasCommentItem, CanvasCommentPage } from '@/types/canvas'

export const commentsApi = {
    getComments(tutorialId: string | number, page = 1, size = 20): Promise<CanvasCommentPage> {
        return canvasRepository.getComments(tutorialId, page, size)
    },
    createComment(
        tutorialId: string | number,
        input: { content: string; parentId?: string | number | null },
    ): Promise<CanvasCommentItem> {
        return canvasRepository.createComment(tutorialId, input)
    },
}
