import { commentsApi } from '@/api/commentsApi'
import { interactionApi } from '@/api/interactionApi'
import { progressApi } from '@/api/progressApi'
import { workspaceApi } from '@/api/workspaceApi'
import type {
    CanvasCommentItem,
    CanvasCommentPage,
    CanvasNote,
    CanvasNoteContentType,
    CanvasProgressDTO,
    CanvasWorkspaceViewModel,
} from '@/types/canvas'
export async function getCanvasWorkspace(tutorialId: string | number): Promise<CanvasWorkspaceViewModel> {
    return workspaceApi.getWorkspace(tutorialId)
}

export async function reportCanvasProgress(
    tutorialId: string | number,
    input: {
        lastPositionMs: number
        progressPercent: number
        currentStepIndex?: number | null
    },
): Promise<CanvasProgressDTO> {
    return progressApi.updateProgress(tutorialId, {
        lastPositionMs: input.lastPositionMs,
        progressPercent: input.progressPercent,
        currentStepIndex: input.currentStepIndex ?? null,
    })
}

export async function getCanvasComments(
    tutorialId: string | number,
    page = 1,
    size = 20,
): Promise<CanvasCommentPage> {
    return commentsApi.getComments(tutorialId, page, size)
}

export function createCanvasComment(
    tutorialId: string | number,
    input: { content: string; parentId?: string | number | null; rootId?: string | number | null },
): Promise<CanvasCommentItem> {
    return commentsApi.createComment(tutorialId, input)
}

export function likeCanvasTutorial(
    tutorialId: string | number,
): Promise<{ tutorialId: string | number; liked: true; likeCount: number }> {
    return interactionApi.likeTutorial(tutorialId)
}

export function unlikeCanvasTutorial(
    tutorialId: string | number,
): Promise<{ tutorialId: string | number; liked: false; likeCount: number }> {
    return interactionApi.unlikeTutorial(tutorialId)
}

export function saveCanvasTutorial(
    tutorialId: string | number,
): Promise<{ tutorialId: string | number; saved: true; saveCount: number }> {
    return interactionApi.saveTutorial(tutorialId)
}

export function unsaveCanvasTutorial(
    tutorialId: string | number,
): Promise<{ tutorialId: string | number; saved: false; saveCount: number }> {
    return interactionApi.unsaveTutorial(tutorialId)
}

export function followCanvasAuthor(
    userId: string | number,
): Promise<{ userId: string | number; followed: true; followerCount: number }> {
    return interactionApi.followUser(userId)
}

export function unfollowCanvasAuthor(
    userId: string | number,
): Promise<{ userId: string | number; followed: false; followerCount: number }> {
    return interactionApi.unfollowUser(userId)
}

export function getCanvasMyNote(tutorialId: string | number): Promise<CanvasNote | null> {
    const raw = localStorage.getItem(`meow:notes:${String(tutorialId)}`)
    if (!raw) return Promise.resolve(null)
    return Promise.resolve({
        id: `local-${String(tutorialId)}`,
        tutorialId,
        content: raw,
        contentType: 'MARKDOWN',
        updatedAt: new Date().toISOString(),
    })
}

export function saveCanvasMyNote(
    tutorialId: string | number,
    input: { content: string; contentType: CanvasNoteContentType },
): Promise<CanvasNote> {
    const key = `meow:notes:${String(tutorialId)}`
    if (input.content.trim()) {
        localStorage.setItem(key, input.content)
    } else {
        localStorage.removeItem(key)
    }
    return Promise.resolve({
        id: `local-${String(tutorialId)}`,
        tutorialId,
        content: input.content,
        contentType: input.contentType,
        updatedAt: new Date().toISOString(),
    })
}

export async function toggleCanvasLike(
    tutorialId: string | number,
    liked: boolean,
): Promise<{ liked: boolean; likeCount: number }> {
    return liked ? likeCanvasTutorial(tutorialId) : unlikeCanvasTutorial(tutorialId)
}

export async function toggleCanvasSave(
    tutorialId: string | number,
    saved: boolean,
): Promise<{ saved: boolean; saveCount: number }> {
    const result = saved ? await saveCanvasTutorial(tutorialId) : await unsaveCanvasTutorial(tutorialId)
    return { saved: result.saved, saveCount: result.saveCount }
}

export async function toggleCanvasSubscribe(
    authorId: string | number,
    subscribed: boolean,
): Promise<{ subscribed: boolean; subscriberCount: number }> {
    const result = subscribed ? await followCanvasAuthor(authorId) : await unfollowCanvasAuthor(authorId)
    return { subscribed: result.followed, subscriberCount: result.followerCount }
}
