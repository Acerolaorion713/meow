import { adaptCanvasCommentPage } from '@/api/canvas/canvasAdapter'
import { request } from '@/utils/api'
import type { PageResponse } from '@/types/api'
import type { CanvasCommentDTO, CanvasCommentItem, CanvasCommentPage } from '@/types/canvas'

export async function getRealComments(
    tutorialId: string | number,
    page = 1,
    size = 20,
): Promise<CanvasCommentPage> {
    const response = await request<PageResponse<CanvasCommentDTO>>(
        `/api/tutorials/${String(tutorialId)}/comments`,
        {
            params: { page, size },
        },
    )
    return adaptCanvasCommentPage(response, tutorialId)
}

export function createRealComment(
    tutorialId: string | number,
    input: { content: string; parentId?: string | number | null },
): Promise<CanvasCommentItem> {
    return request<CanvasCommentDTO>(`/api/tutorials/${String(tutorialId)}/comments`, {
        method: 'POST',
        data: {
            content: input.content,
            parentId: input.parentId ?? null,
        },
    }).then((comment) => {
        const [item] = adaptCanvasCommentPage(
            { items: [comment], page: 1, size: 1, total: 1, hasNext: false },
            tutorialId,
        ).items
        if (!item) {
            throw new Error('Comment response is empty')
        }
        return item
    })
}
