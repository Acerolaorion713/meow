/**
 * @deprecated
 * Compatibility layer for legacy canvas API imports.
 * New code should use src/api/*Api.ts facades.
 */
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

export function getMockCanvasWorkspace(tutorialId: string | number): Promise<CanvasWorkspaceViewModel> {
    return workspaceApi.getWorkspace(tutorialId)
}

export function getMockCanvasComments(
    tutorialId: string | number,
    page = 1,
    size = 20,
): Promise<CanvasCommentPage> {
    return commentsApi.getComments(tutorialId, page, size)
}

export function getMockCanvasMyNote(tutorialId: string | number): Promise<CanvasNote | null> {
    const raw = localStorage.getItem(noteKey(tutorialId))
    return Promise.resolve(raw ? (JSON.parse(raw) as CanvasNote) : null)
}

export function saveMockCanvasMyNote(
    tutorialId: string | number,
    input: { content: string; contentType: CanvasNoteContentType },
): Promise<CanvasNote> {
    const note: CanvasNote = {
        id: `note-${String(tutorialId)}`,
        tutorialId,
        content: input.content,
        contentType: input.contentType,
        updatedAt: new Date().toISOString(),
    }
    localStorage.setItem(noteKey(tutorialId), JSON.stringify(note))
    return Promise.resolve(note)
}

export function createMockCanvasComment(
    tutorialId: string | number,
    input: { content: string; parentId?: string | number | null; rootId?: string | number | null },
): Promise<CanvasCommentItem> {
    return commentsApi.createComment(tutorialId, input)
}

export function reportMockCanvasProgress(
    tutorialId: string | number,
    input: { lastPositionMs: number; progressPercent: number; currentStepIndex?: number | null },
): Promise<CanvasProgressDTO> {
    return progressApi.updateProgress(tutorialId, {
        lastPositionMs: input.lastPositionMs,
        progressPercent: input.progressPercent,
        currentStepIndex: input.currentStepIndex ?? null,
    })
}

export function likeMockCanvasTutorial(
    tutorialId: string | number,
): Promise<{ tutorialId: string | number; liked: true; likeCount: number }> {
    return interactionApi.setTutorialLike(tutorialId, true) as Promise<{
        tutorialId: string | number
        liked: true
        likeCount: number
    }>
}

export function unlikeMockCanvasTutorial(
    tutorialId: string | number,
): Promise<{ tutorialId: string | number; liked: false; likeCount: number }> {
    return interactionApi.setTutorialLike(tutorialId, false) as Promise<{
        tutorialId: string | number
        liked: false
        likeCount: number
    }>
}

export function saveMockCanvasTutorial(
    tutorialId: string | number,
): Promise<{ tutorialId: string | number; saved: true; saveCount: number }> {
    return interactionApi.setTutorialSave(tutorialId, true) as Promise<{
        tutorialId: string | number
        saved: true
        saveCount: number
    }>
}

export function unsaveMockCanvasTutorial(
    tutorialId: string | number,
): Promise<{ tutorialId: string | number; saved: false; saveCount: number }> {
    return interactionApi.setTutorialSave(tutorialId, false) as Promise<{
        tutorialId: string | number
        saved: false
        saveCount: number
    }>
}

export function followMockCanvasAuthor(
    userId: string | number,
): Promise<{ userId: string | number; followed: true; followerCount: number }> {
    return interactionApi.setUserFollow(userId, true) as Promise<{
        userId: string | number
        followed: true
        followerCount: number
    }>
}

export function unfollowMockCanvasAuthor(
    userId: string | number,
): Promise<{ userId: string | number; followed: false; followerCount: number }> {
    return interactionApi.setUserFollow(userId, false) as Promise<{
        userId: string | number
        followed: false
        followerCount: number
    }>
}

function noteKey(tutorialId: string | number): string {
    return `meow-mock-note:${String(tutorialId)}`
}
