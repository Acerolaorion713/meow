import { shouldUseRealApi } from '@/api/env'
import { createCanvasComment as createRemoteCanvasComment, getCanvasComments as getRemoteCanvasComments } from '@/api/canvas/canvasApi'
import { createMockComment, getMockComments } from '@/api/mock/mockCommentsApi'
import type { CanvasCommentItem, CanvasCommentPage } from '@/types/canvas'

export const commentsApi = {
    getComments(tutorialId: string | number, page = 1, size = 20): Promise<CanvasCommentPage> {
        return shouldUseRealApi('comments') ? getRemoteCanvasComments(tutorialId, page, size) : getMockComments(tutorialId, page, size)
    },
    createComment(
        tutorialId: string | number,
        input: { content: string; parentId?: string | number | null },
    ): Promise<CanvasCommentItem> {
        return shouldUseRealApi('comments') ? createRemoteCanvasComment(tutorialId, input) : createMockComment(tutorialId, input)
    },
}
