/**
 * @deprecated
 * Compatibility layer for legacy page, store, and composable imports.
 * New code should use src/api/*Api.ts facades.
 * This file should not choose mock/real mode or read public/mock directly.
 */
import { getCanvasMyNote as getRemoteCanvasMyNote, saveCanvasMyNote as saveRemoteCanvasMyNote } from '@/api/canvas/canvasApi'
import { commentsApi } from '@/api/commentsApi'
import { shouldUseRealApi } from '@/api/env'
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
    return interactionApi.setTutorialLike(tutorialId, true) as Promise<{ tutorialId: string | number; liked: true; likeCount: number }>
}

export function unlikeCanvasTutorial(
    tutorialId: string | number,
): Promise<{ tutorialId: string | number; liked: false; likeCount: number }> {
    return interactionApi.setTutorialLike(tutorialId, false) as Promise<{ tutorialId: string | number; liked: false; likeCount: number }>
}

export function saveCanvasTutorial(
    tutorialId: string | number,
): Promise<{ tutorialId: string | number; saved: true; saveCount: number }> {
    return interactionApi.setTutorialSave(tutorialId, true) as Promise<{ tutorialId: string | number; saved: true; saveCount: number }>
}

export function unsaveCanvasTutorial(
    tutorialId: string | number,
): Promise<{ tutorialId: string | number; saved: false; saveCount: number }> {
    return interactionApi.setTutorialSave(tutorialId, false) as Promise<{ tutorialId: string | number; saved: false; saveCount: number }>
}

export function followCanvasAuthor(
    userId: string | number,
): Promise<{ userId: string | number; followed: true; followerCount: number }> {
    return interactionApi.setUserFollow(userId, true) as Promise<{ userId: string | number; followed: true; followerCount: number }>
}

export function unfollowCanvasAuthor(
    userId: string | number,
): Promise<{ userId: string | number; followed: false; followerCount: number }> {
    return interactionApi.setUserFollow(userId, false) as Promise<{ userId: string | number; followed: false; followerCount: number }>
}

export function getCanvasMyNote(tutorialId: string | number): Promise<CanvasNote | null> {
    if (!shouldUseRealApi('notes')) return getLocalCanvasMyNote(tutorialId)
    return getRemoteCanvasMyNote(tutorialId)
}

export function saveCanvasMyNote(
    tutorialId: string | number,
    input: { content: string; contentType: CanvasNoteContentType },
): Promise<CanvasNote> {
    if (!shouldUseRealApi('notes')) return saveLocalCanvasMyNote(tutorialId, input)
    return saveRemoteCanvasMyNote(tutorialId, input)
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

function noteKey(tutorialId: string | number): string {
    return `meow-mock-note:${String(tutorialId)}`
}

function getLocalCanvasMyNote(tutorialId: string | number): Promise<CanvasNote | null> {
    const raw = localStorage.getItem(noteKey(tutorialId))
    return Promise.resolve(raw ? (JSON.parse(raw) as CanvasNote) : null)
}

function saveLocalCanvasMyNote(
    tutorialId: string | number,
    input: { content: string; contentType: CanvasNoteContentType },
): Promise<CanvasNote> {
    const note: CanvasNote = {
        id: String(tutorialId),
        tutorialId,
        content: input.content,
        contentType: input.contentType,
        updatedAt: new Date().toISOString(),
    }
    localStorage.setItem(noteKey(tutorialId), JSON.stringify(note))
    return Promise.resolve(note)
}
