import { adaptCanvasCommentPage } from '@/api/canvas/canvasAdapter'
import type { CanvasCommentDTO, CanvasCommentItem, CanvasCommentPage } from '@/types/canvas'

async function loadComments(tutorialId: string | number): Promise<CanvasCommentDTO[]> {
    const response = await fetch(`/mock/data/comments/tutorial-${encodeURIComponent(String(tutorialId))}.comments.json`)
    if (response.ok) return response.json() as Promise<CanvasCommentDTO[]>
    return []
}

export async function getMockComments(
    tutorialId: string | number,
    page = 1,
    size = 20,
): Promise<CanvasCommentPage> {
    const comments = await loadComments(tutorialId)
    const localRaw = localStorage.getItem(`meow-mock-comments:${String(tutorialId)}`)
    const local = localRaw ? (JSON.parse(localRaw) as CanvasCommentDTO[]) : []
    const items = [...local, ...comments]
    const start = (page - 1) * size
    return adaptCanvasCommentPage(
        {
            items: items.slice(start, start + size),
            page,
            size,
            total: items.length,
            hasNext: start + size < items.length,
        },
        tutorialId,
    )
}

export function createMockComment(
    tutorialId: string | number,
    input: { content: string; parentId?: string | number | null },
): Promise<CanvasCommentItem> {
    const dto: CanvasCommentDTO = {
        id: Date.now(),
        content: input.content,
        createdAt: new Date().toISOString(),
        parentId: input.parentId ?? null,
        replyCount: 0,
        author: {
            id: 1,
            nickname: 'Alice',
            avatar: { resourceId: 1, url: '/mock/assets/images/avatars/avatar-alice.svg' },
        },
        replies: [],
    }
    const key = `meow-mock-comments:${String(tutorialId)}`
    const raw = localStorage.getItem(key)
    const items = raw ? (JSON.parse(raw) as CanvasCommentDTO[]) : []
    localStorage.setItem(key, JSON.stringify([dto, ...items]))
    const item = adaptCanvasCommentPage({ items: [dto], page: 1, size: 1, total: 1, hasNext: false }, tutorialId).items[0]
    if (!item) throw new Error('Mock comment response is empty')
    return Promise.resolve(item)
}
