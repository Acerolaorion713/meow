import { adaptCanvasCommentPage } from './canvasAdapter'
import { adaptWorkspace, loadWorkspaceSource } from './workspaceAdapter'
import { request } from '@/utils/api'
import type { PageResponse } from '@/types/api'
import type {
    CanvasCommentDTO,
    CanvasCommentItem,
    CanvasCommentPage,
    CanvasNote,
    CanvasWorkspaceViewModel,
} from '@/types/canvas'
import type { ProgressDTO, UpdateProgressRequest } from '@/types/progress'
import type { WorkspaceDTO } from '@/types/workspace'
import { requestNullable } from '@/utils/api'

export async function getWorkspace(tutorialId: string | number): Promise<CanvasWorkspaceViewModel> {
    const dto = await request<WorkspaceDTO>(`/api/tutorials/${String(tutorialId)}/workspace`, {
        optionalAuth: true,
    })
    const source = await loadWorkspaceSource(dto.source)
    return adaptWorkspace(dto, source.text)
}

export function updateProgress(
    tutorialId: string | number,
    payload: UpdateProgressRequest,
): Promise<ProgressDTO | null> {
    if (String(tutorialId).trim() === '') {
        return Promise.resolve(null)
    }
    return request<ProgressDTO>(`/api/tutorials/${String(tutorialId)}/progress`, {
        method: 'PATCH',
        data: payload,
    })
}

export async function getComments(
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

export function createComment(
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

export function getMyNote(tutorialId: string | number): Promise<CanvasNote | null> {
    return requestNullable<CanvasNote>(`/api/tutorials/${String(tutorialId)}/note`)
}

export function saveMyNote(
    tutorialId: string | number,
    input: { content: string; contentType: CanvasNote['contentType'] },
): Promise<CanvasNote | null> {
    return requestNullable<CanvasNote>(`/api/tutorials/${String(tutorialId)}/note`, {
        method: 'PUT',
        data: input,
    })
}

export function likeTutorial(
    tutorialId: string | number,
): Promise<{ tutorialId: string | number; liked: true; likeCount: number }> {
    return request<{ tutorialId: string | number; liked: true; likeCount: number }>(
        `/api/tutorials/${String(tutorialId)}/like`,
        { method: 'POST' },
    )
}

export function unlikeTutorial(
    tutorialId: string | number,
): Promise<{ tutorialId: string | number; liked: false; likeCount: number }> {
    return request<{ tutorialId: string | number; liked: false; likeCount: number }>(
        `/api/tutorials/${String(tutorialId)}/like`,
        { method: 'DELETE' },
    )
}

export function saveTutorial(
    tutorialId: string | number,
): Promise<{ tutorialId: string | number; saved: true; saveCount: number }> {
    return request<{ tutorialId: string | number; saved: true; saveCount: number }>(
        `/api/tutorials/${String(tutorialId)}/save`,
        { method: 'POST' },
    )
}

export function unsaveTutorial(
    tutorialId: string | number,
): Promise<{ tutorialId: string | number; saved: false; saveCount: number }> {
    return request<{ tutorialId: string | number; saved: false; saveCount: number }>(
        `/api/tutorials/${String(tutorialId)}/save`,
        { method: 'DELETE' },
    )
}

export function followUser(
    userId: string | number,
): Promise<{ userId: string | number; followed: true; followerCount: number }> {
    return request<{ userId: string | number; followed: true; followerCount: number }>(
        `/api/users/${String(userId)}/follow`,
        { method: 'POST' },
    )
}

export function unfollowUser(
    userId: string | number,
): Promise<{ userId: string | number; followed: false; followerCount: number }> {
    return request<{ userId: string | number; followed: false; followerCount: number }>(
        `/api/users/${String(userId)}/follow`,
        { method: 'DELETE' },
    )
}

export const canvasRepository = {
    getWorkspace,
    updateProgress,
    getComments,
    createComment,
    getMyNote,
    saveMyNote,
    likeTutorial,
    unlikeTutorial,
    saveTutorial,
    unsaveTutorial,
    followUser,
    unfollowUser,
}
