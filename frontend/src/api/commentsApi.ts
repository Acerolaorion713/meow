import { createRealComment, getRealComments } from '@/api/real/commentsRealApi'
import type { CanvasCommentItem, CanvasCommentPage } from '@/types/canvas'

export const commentsApi = {
    getComments(tutorialId: string | number, page = 1, size = 20): Promise<CanvasCommentPage> {
        return getRealComments(tutorialId, page, size)
    },
    createComment(
        tutorialId: string | number,
        input: { content: string; parentId?: string | number | null },
    ): Promise<CanvasCommentItem> {
        return createRealComment(tutorialId, input)
    },
}
