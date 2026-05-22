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
} from '@/api/canvas/canvasMockApi'
import {
    createCanvasComment as createRemoteCanvasComment,
    followCanvasAuthor as followRemoteCanvasAuthor,
    getCanvasComments as getRemoteCanvasComments,
    getCanvasMyNote as getRemoteCanvasMyNote,
    getCanvasWorkspace as getRemoteCanvasWorkspace,
    likeCanvasTutorial as likeRemoteCanvasTutorial,
    reportCanvasProgress as reportRemoteCanvasProgress,
    saveCanvasMyNote as saveRemoteCanvasMyNote,
    saveCanvasTutorial as saveRemoteCanvasTutorial,
    unfollowCanvasAuthor as unfollowRemoteCanvasAuthor,
    unlikeCanvasTutorial as unlikeRemoteCanvasTutorial,
    unsaveCanvasTutorial as unsaveRemoteCanvasTutorial,
} from '@/api/canvas/canvasApi'
import type {
    CanvasCommentItem,
    CanvasCommentPage,
    CanvasNote,
    CanvasNoteContentType,
    CanvasProgressDTO,
    CanvasWorkspaceViewModel,
} from '@/types/canvas'

const USE_MOCK = import.meta.env.VITE_USE_MOCK !== 'false'

export async function getCanvasWorkspace(tutorialId: string | number): Promise<CanvasWorkspaceViewModel> {
    if (USE_MOCK) return getMockCanvasWorkspace(tutorialId)
    return getRemoteCanvasWorkspace(tutorialId)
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
    return reportRemoteCanvasProgress(tutorialId, input)
}

export async function getCanvasComments(
    tutorialId: string | number,
    page = 1,
    size = 20,
): Promise<CanvasCommentPage> {
    if (USE_MOCK) return getMockCanvasComments(tutorialId, page, size)
    return getRemoteCanvasComments(tutorialId, page, size)
}

export function createCanvasComment(
    tutorialId: string | number,
    input: { content: string; parentId?: string | number | null; rootId?: string | number | null },
): Promise<CanvasCommentItem> {
    if (USE_MOCK) return createMockCanvasComment(tutorialId, input)
    return createRemoteCanvasComment(tutorialId, input)
}

export function likeCanvasTutorial(
    tutorialId: string | number,
): Promise<{ tutorialId: string | number; liked: true; likeCount: number }> {
    if (USE_MOCK) return likeMockCanvasTutorial(tutorialId)
    return likeRemoteCanvasTutorial(tutorialId)
}

export function unlikeCanvasTutorial(
    tutorialId: string | number,
): Promise<{ tutorialId: string | number; liked: false; likeCount: number }> {
    if (USE_MOCK) return unlikeMockCanvasTutorial(tutorialId)
    return unlikeRemoteCanvasTutorial(tutorialId)
}

export function saveCanvasTutorial(
    tutorialId: string | number,
): Promise<{ tutorialId: string | number; saved: true; saveCount: number }> {
    if (USE_MOCK) return saveMockCanvasTutorial(tutorialId)
    return saveRemoteCanvasTutorial(tutorialId)
}

export function unsaveCanvasTutorial(
    tutorialId: string | number,
): Promise<{ tutorialId: string | number; saved: false; saveCount: number }> {
    if (USE_MOCK) return unsaveMockCanvasTutorial(tutorialId)
    return unsaveRemoteCanvasTutorial(tutorialId)
}

export function followCanvasAuthor(
    userId: string | number,
): Promise<{ userId: string | number; followed: true; followerCount: number }> {
    if (USE_MOCK) return followMockCanvasAuthor(userId)
    return followRemoteCanvasAuthor(userId)
}

export function unfollowCanvasAuthor(
    userId: string | number,
): Promise<{ userId: string | number; followed: false; followerCount: number }> {
    if (USE_MOCK) return unfollowMockCanvasAuthor(userId)
    return unfollowRemoteCanvasAuthor(userId)
}

export function getCanvasMyNote(tutorialId: string | number): Promise<CanvasNote | null> {
    if (USE_MOCK) return getMockCanvasMyNote(tutorialId)
    return getRemoteCanvasMyNote(tutorialId)
}

export function saveCanvasMyNote(
    tutorialId: string | number,
    input: { content: string; contentType: CanvasNoteContentType },
): Promise<CanvasNote> {
    if (USE_MOCK) return saveMockCanvasMyNote(tutorialId, input)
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
