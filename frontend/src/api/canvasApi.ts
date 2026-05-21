import { request } from '@/utils/api'
import {
    createMockCanvasComment,
    followMockCanvasAuthor,
    getMockCanvasComments,
    getMockCanvasMyNote,
    getMockCanvasWorkspace,
    likeMockCanvasTutorial,
    reportMockCanvasProgress,
    saveMockCanvasMyNote,
    saveMockCanvasTutorial,
    unfollowMockCanvasAuthor,
    unlikeMockCanvasTutorial,
    unsaveMockCanvasTutorial,
} from '@/api/mockCanvasApi'
import { adaptCanvasCommentPage, adaptCanvasWorkspace } from '@/api/canvasAdapter'
import type {
    CanvasCommentDTO,
    CanvasCommentItem,
    CanvasCommentPage,
    CanvasNote,
    CanvasNoteContentType,
    CanvasProgressDTO,
    CanvasWorkspaceDTO,
    CanvasWorkspaceViewModel,
    PageResponse,
} from '@/types/canvas'

const USE_MOCK = import.meta.env.VITE_USE_MOCK !== 'false'

async function fetchText(url: string): Promise<string> {
    const response = await fetch(url)
    if (!response.ok) {
        throw new Error(`${url} load failed (${String(response.status)})`)
    }
    return response.text()
}

export async function getCanvasWorkspace(tutorialId: string | number): Promise<CanvasWorkspaceViewModel> {
    if (USE_MOCK) return getMockCanvasWorkspace(tutorialId)

    const workspace = await request<CanvasWorkspaceDTO>(`/api/tutorials/${String(tutorialId)}/workspace`)
    const tutorialSource = await fetchText(workspace.source.url)
    return adaptCanvasWorkspace(workspace, tutorialSource)
}

export async function reportCanvasProgress(
    tutorialId: string | number,
    input: {
        lastPositionMs: number
        progressPercent: number
        currentStepIndex?: number | null
    },
): Promise<CanvasProgressDTO> {
    if (USE_MOCK) return reportMockCanvasProgress(tutorialId, input)
    return request<CanvasProgressDTO>(`/api/tutorials/${String(tutorialId)}/progress`, {
        method: 'PATCH',
        data: {
            lastPositionMs: input.lastPositionMs,
            progressPercent: input.progressPercent,
            currentStepIndex: input.currentStepIndex ?? null,
        },
    })
}

export async function getCanvasComments(
    tutorialId: string | number,
    page = 1,
    size = 20,
): Promise<CanvasCommentPage> {
    if (USE_MOCK) return getMockCanvasComments(tutorialId, page, size)
    const response = await request<PageResponse<CanvasCommentDTO>>(
        `/api/tutorials/${String(tutorialId)}/comments`,
        {
            params: { page, size },
        },
    )
    return adaptCanvasCommentPage(response, tutorialId)
}

export function createCanvasComment(
    tutorialId: string | number,
    input: { content: string; parentId?: string | number | null; rootId?: string | number | null },
): Promise<CanvasCommentItem> {
    if (USE_MOCK) return createMockCanvasComment(tutorialId, input)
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

export function likeCanvasTutorial(
    tutorialId: string | number,
): Promise<{ tutorialId: string | number; liked: true; likeCount: number }> {
    if (USE_MOCK) return likeMockCanvasTutorial(tutorialId)
    return request<{ tutorialId: string | number; liked: true; likeCount: number }>(
        `/api/tutorials/${String(tutorialId)}/like`,
        { method: 'POST' },
    )
}

export function unlikeCanvasTutorial(
    tutorialId: string | number,
): Promise<{ tutorialId: string | number; liked: false; likeCount: number }> {
    if (USE_MOCK) return unlikeMockCanvasTutorial(tutorialId)
    return request<{ tutorialId: string | number; liked: false; likeCount: number }>(
        `/api/tutorials/${String(tutorialId)}/like`,
        { method: 'DELETE' },
    )
}

export function saveCanvasTutorial(
    tutorialId: string | number,
): Promise<{ tutorialId: string | number; saved: true; saveCount: number }> {
    if (USE_MOCK) return saveMockCanvasTutorial(tutorialId)
    return request<{ tutorialId: string | number; saved: true; saveCount: number }>(
        `/api/tutorials/${String(tutorialId)}/save`,
        { method: 'POST' },
    )
}

export function unsaveCanvasTutorial(
    tutorialId: string | number,
): Promise<{ tutorialId: string | number; saved: false; saveCount: number }> {
    if (USE_MOCK) return unsaveMockCanvasTutorial(tutorialId)
    return request<{ tutorialId: string | number; saved: false; saveCount: number }>(
        `/api/tutorials/${String(tutorialId)}/save`,
        { method: 'DELETE' },
    )
}

export function followCanvasAuthor(
    userId: string | number,
): Promise<{ userId: string | number; followed: true; followerCount: number }> {
    if (USE_MOCK) return followMockCanvasAuthor(userId)
    return request<{ userId: string | number; followed: true; followerCount: number }>(
        `/api/users/${String(userId)}/follow`,
        { method: 'POST' },
    )
}

export function unfollowCanvasAuthor(
    userId: string | number,
): Promise<{ userId: string | number; followed: false; followerCount: number }> {
    if (USE_MOCK) return unfollowMockCanvasAuthor(userId)
    return request<{ userId: string | number; followed: false; followerCount: number }>(
        `/api/users/${String(userId)}/follow`,
        { method: 'DELETE' },
    )
}

export function getCanvasMyNote(tutorialId: string | number): Promise<CanvasNote | null> {
    if (USE_MOCK) return getMockCanvasMyNote(tutorialId)
    return Promise.resolve(null)
}

export function saveCanvasMyNote(
    tutorialId: string | number,
    input: { content: string; contentType: CanvasNoteContentType },
): Promise<CanvasNote> {
    if (USE_MOCK) return saveMockCanvasMyNote(tutorialId, input)
    const note: CanvasNote = {
        id: `local-note-${String(tutorialId)}`,
        tutorialId,
        content: input.content,
        contentType: input.contentType,
        updatedAt: new Date().toISOString(),
    }
    localStorage.setItem(`meow:canvas:note:${String(tutorialId)}`, JSON.stringify(note))
    return Promise.resolve(note)
}

export async function toggleCanvasLike(
    tutorialId: string | number,
    liked: boolean,
): Promise<{ liked: boolean; likeCount: number }> {
    return liked ? likeCanvasTutorial(tutorialId) : unlikeCanvasTutorial(tutorialId)
}

export async function toggleCanvasFavorite(
    tutorialId: string | number,
    favorited: boolean,
): Promise<{ favorited: boolean; favoriteCount: number }> {
    const result = favorited ? await saveCanvasTutorial(tutorialId) : await unsaveCanvasTutorial(tutorialId)
    return { favorited: result.saved, favoriteCount: result.saveCount }
}

export async function toggleCanvasSubscribe(
    authorId: string | number,
    subscribed: boolean,
): Promise<{ subscribed: boolean; subscriberCount: number }> {
    const result = subscribed ? await followCanvasAuthor(authorId) : await unfollowCanvasAuthor(authorId)
    return { subscribed: result.followed, subscriberCount: result.followerCount }
}
