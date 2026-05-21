import { request } from '@/utils/api'
import {
    createMockCanvasComment,
    getMockCanvasComments,
    getMockCanvasMyNote,
    getMockCanvasWorkspace,
    saveMockCanvasMyNote,
    toggleMockCanvasFavorite,
    toggleMockCanvasLike,
    toggleMockCanvasSubscribe,
} from '@/api/mockCanvasApi'
import type {
    CanvasCommentItem,
    CanvasCommentPage,
    CanvasNote,
    CanvasNoteContentType,
    CanvasWorkspaceData,
} from '@/types/canvas'

const USE_MOCK = import.meta.env.VITE_USE_MOCK !== 'false'

export function getCanvasWorkspace(tutorialId: string | number): Promise<CanvasWorkspaceData> {
    if (USE_MOCK) return getMockCanvasWorkspace(tutorialId)
    return request<CanvasWorkspaceData>(`/api/tutorials/${String(tutorialId)}/workspace`)
}

export function getCanvasComments(
    tutorialId: string | number,
    page = 1,
    size = 20,
): Promise<CanvasCommentPage> {
    if (USE_MOCK) return getMockCanvasComments(tutorialId, page, size)
    return request<CanvasCommentPage>(`/api/tutorials/${String(tutorialId)}/comments`, {
        params: { page, size },
    })
}

export function getCanvasMyNote(tutorialId: string | number): Promise<CanvasNote | null> {
    if (USE_MOCK) return getMockCanvasMyNote(tutorialId)
    return request<CanvasNote | null>(`/api/tutorials/${String(tutorialId)}/my-note`)
}

export function saveCanvasMyNote(
    tutorialId: string | number,
    input: { content: string; contentType: CanvasNoteContentType },
): Promise<CanvasNote> {
    if (USE_MOCK) return saveMockCanvasMyNote(tutorialId, input)
    return request<CanvasNote>(`/api/tutorials/${String(tutorialId)}/my-note`, {
        method: 'PUT',
        data: input,
    })
}

export function createCanvasComment(
    tutorialId: string | number,
    input: { content: string; parentId?: string | number | null; rootId?: string | number | null },
): Promise<CanvasCommentItem> {
    if (USE_MOCK) return createMockCanvasComment(tutorialId, input)
    return request<CanvasCommentItem>(`/api/tutorials/${String(tutorialId)}/comments`, {
        method: 'POST',
        data: input,
    })
}

export function toggleCanvasLike(
    tutorialId: string | number,
    liked: boolean,
): Promise<{ liked: boolean; likeCount: number }> {
    if (USE_MOCK) return toggleMockCanvasLike(tutorialId, liked)
    return request<{ liked: boolean; likeCount: number }>(`/api/tutorials/${String(tutorialId)}/like`, {
        method: liked ? 'POST' : 'DELETE',
    })
}

export function toggleCanvasFavorite(
    tutorialId: string | number,
    favorited: boolean,
): Promise<{ favorited: boolean; favoriteCount: number }> {
    if (USE_MOCK) return toggleMockCanvasFavorite(tutorialId, favorited)
    return request<{ favorited: boolean; favoriteCount: number }>(`/api/tutorials/${String(tutorialId)}/favorite`, {
        method: favorited ? 'POST' : 'DELETE',
    })
}

export function toggleCanvasSubscribe(
    authorId: string | number,
    subscribed: boolean,
): Promise<{ subscribed: boolean; subscriberCount: number }> {
    if (USE_MOCK) return toggleMockCanvasSubscribe(authorId, subscribed)
    return request<{ subscribed: boolean; subscriberCount: number }>(`/api/authors/${String(authorId)}/subscribe`, {
        method: subscribed ? 'POST' : 'DELETE',
    })
}
