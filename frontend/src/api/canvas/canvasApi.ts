/**
 * @deprecated
 * Compatibility layer for legacy page, store, and composable imports.
 * New code should use src/api/*Api.ts facades.
 * This file should not choose mock/real mode or read public/mock directly.
 */
import { adaptCanvasCommentPage, adaptCanvasWorkspace } from '@/api/canvas/canvasAdapter'
import { request } from '@/utils/api'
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

async function fetchText(url: string): Promise<string> {
    const response = await fetch(url)
    if (!response.ok) {
        throw new Error(`${url} load failed (${String(response.status)})`)
    }
    return response.text()
}

export async function getCanvasWorkspace(tutorialId: string | number): Promise<CanvasWorkspaceViewModel> {
    const workspace = await request<CanvasWorkspaceDTO>(`/api/tutorials/${String(tutorialId)}/workspace`)
    const tutorialSource = await fetchText(workspace.source.url)
    return adaptCanvasWorkspace(workspace, tutorialSource)
}

export function reportCanvasProgress(
    tutorialId: string | number,
    input: {
        lastPositionMs: number
        progressPercent: number
        currentStepIndex?: number | null
    },
): Promise<CanvasProgressDTO> {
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

export function likeCanvasTutorial(
    tutorialId: string | number,
): Promise<{ tutorialId: string | number; liked: true; likeCount: number }> {
    return request<{ tutorialId: string | number; liked: true; likeCount: number }>(
        `/api/tutorials/${String(tutorialId)}/like`,
        { method: 'POST' },
    )
}

export function unlikeCanvasTutorial(
    tutorialId: string | number,
): Promise<{ tutorialId: string | number; liked: false; likeCount: number }> {
    return request<{ tutorialId: string | number; liked: false; likeCount: number }>(
        `/api/tutorials/${String(tutorialId)}/like`,
        { method: 'DELETE' },
    )
}

export function saveCanvasTutorial(
    tutorialId: string | number,
): Promise<{ tutorialId: string | number; saved: true; saveCount: number }> {
    return request<{ tutorialId: string | number; saved: true; saveCount: number }>(
        `/api/tutorials/${String(tutorialId)}/save`,
        { method: 'POST' },
    )
}

export function unsaveCanvasTutorial(
    tutorialId: string | number,
): Promise<{ tutorialId: string | number; saved: false; saveCount: number }> {
    return request<{ tutorialId: string | number; saved: false; saveCount: number }>(
        `/api/tutorials/${String(tutorialId)}/save`,
        { method: 'DELETE' },
    )
}

export function followCanvasAuthor(
    userId: string | number,
): Promise<{ userId: string | number; followed: true; followerCount: number }> {
    return request<{ userId: string | number; followed: true; followerCount: number }>(
        `/api/users/${String(userId)}/follow`,
        { method: 'POST' },
    )
}

export function unfollowCanvasAuthor(
    userId: string | number,
): Promise<{ userId: string | number; followed: false; followerCount: number }> {
    return request<{ userId: string | number; followed: false; followerCount: number }>(
        `/api/users/${String(userId)}/follow`,
        { method: 'DELETE' },
    )
}

export function getCanvasMyNote(_tutorialId: string | number): Promise<CanvasNote | null> {
    return Promise.resolve(null)
}

export function saveCanvasMyNote(
    tutorialId: string | number,
    input: { content: string; contentType: CanvasNoteContentType },
): Promise<CanvasNote> {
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
