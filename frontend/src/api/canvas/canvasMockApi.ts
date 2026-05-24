import type {
    ApiResponse,
    CanvasAuthorSummary,
    CanvasCommentDTO,
    CanvasCommentItem,
    CanvasCommentPage,
    CanvasNote,
    CanvasNoteContentType,
    CanvasProgressDTO,
    CanvasViewerStateDTO,
    CanvasWorkspaceDTO,
    CanvasWorkspaceViewModel,
    PageResponse,
} from '@/types/canvas'
import { adaptCanvasCommentPage, adaptCanvasWorkspace } from '@/api/canvas/canvasAdapter'

const MOCK_ROOT = '/mock/canvas'
const DEFAULT_TUTORIAL_ID = 'rag-course-intro'
const CURRENT_USER = {
    id: 'mock-current-user',
    nickname: 'Me',
    avatar: null,
}

function noteKey(tutorialId: string | number): string {
    return `meow:canvas:note:${String(tutorialId)}`
}

function commentsKey(tutorialId: string | number): string {
    return `meow:canvas:comments:${String(tutorialId)}`
}

function viewerStateKey(tutorialId: string | number): string {
    return `meow:canvas:viewer-state:${String(tutorialId)}`
}

function progressKey(tutorialId: string | number): string {
    return `meow:canvas:progress:${String(tutorialId)}`
}

function authorStateKey(authorId: string | number): string {
    return `meow:canvas:author-state:${String(authorId)}`
}

async function fetchJson<T>(url: string): Promise<T> {
    const response = await fetch(url)
    if (!response.ok) {
        throw new Error(`${url} load failed (${String(response.status)})`)
    }

    const body = (await response.json()) as ApiResponse<T>
    if (body.code !== 0) {
        const error = new Error(body.message || `${url} request failed`)
        Object.assign(error, { code: body.code })
        throw error
    }
    if (body.data === null) {
        throw new Error(`${url} returned empty data`)
    }
    return body.data
}

async function fetchText(url: string): Promise<string> {
    const response = await fetch(url)
    if (!response.ok) {
        throw new Error(`${url} load failed (${String(response.status)})`)
    }
    return response.text()
}

function readStorage(key: string): unknown {
    try {
        const raw = localStorage.getItem(key)
        return raw ? JSON.parse(raw) : null
    } catch {
        return null
    }
}

function writeStorage(key: string, value: unknown): void {
    localStorage.setItem(key, JSON.stringify(value))
}

function resolveMockTutorialId(tutorialId: string | number): string | number {
    return tutorialId || DEFAULT_TUTORIAL_ID
}

function mockTutorialRoot(tutorialId: string | number): string {
    return `${MOCK_ROOT}/${encodeURIComponent(String(resolveMockTutorialId(tutorialId)))}`
}

function mergeViewerState(
    tutorialId: string | number,
    base: CanvasViewerStateDTO | null,
): CanvasViewerStateDTO | null {
    const stored = readStorage(viewerStateKey(tutorialId)) as Partial<CanvasViewerStateDTO> | null
    const storedProgress = readStorage(progressKey(tutorialId)) as Partial<CanvasProgressDTO> | null
    if (!base && !stored && !storedProgress) return null

    return {
        liked: stored?.liked ?? base?.liked ?? false,
        saved: stored?.saved ?? base?.saved ?? false,
        lastPositionMs: storedProgress?.lastPositionMs ?? stored?.lastPositionMs ?? base?.lastPositionMs ?? 0,
        progressPercent: storedProgress?.progressPercent ?? stored?.progressPercent ?? base?.progressPercent ?? 0,
        currentStepIndex:
            storedProgress?.currentStepIndex ?? stored?.currentStepIndex ?? base?.currentStepIndex ?? null,
    }
}

function mergeWorkspaceState(
    tutorialId: string | number,
    workspace: CanvasWorkspaceDTO,
): CanvasWorkspaceDTO {
    const viewerState = mergeViewerState(tutorialId, workspace.viewerState)
    const authorState = readStorage(authorStateKey(workspace.author.id)) as Pick<
        CanvasAuthorSummary,
        'followed' | 'followerCount'
    > | null

    return {
        ...workspace,
        author: {
            ...workspace.author,
            followed: authorState?.followed ?? workspace.author.followed,
            followerCount: authorState?.followerCount ?? workspace.author.followerCount,
        },
        viewerState,
    }
}

function updateCommentReplyCounts(comment: CanvasCommentDTO): CanvasCommentDTO {
    const replies = comment.replies.map(updateCommentReplyCounts)
    return {
        ...comment,
        replies,
        replyCount: replies.length,
    }
}

function findRootId(items: CanvasCommentItem[], parentId: string | number): string | number | null {
    for (const item of items) {
        if (String(item.id) === String(parentId)) return item.id
        for (const reply of item.replies) {
            if (String(reply.id) === String(parentId)) return reply.rootId ?? item.id
        }
    }
    return null
}

function appendReply(
    items: CanvasCommentItem[],
    rootId: string | number,
    reply: CanvasCommentItem,
): CanvasCommentItem[] {
    return items.map((item) => {
        if (String(item.id) !== String(rootId)) return item
        return {
            ...item,
            replies: [...item.replies, reply],
            replyCount: item.replies.length + 1,
        }
    })
}

export async function getMockCanvasWorkspace(tutorialId: string | number): Promise<CanvasWorkspaceViewModel> {
    const resolvedTutorialId = resolveMockTutorialId(tutorialId)
    let workspace: CanvasWorkspaceDTO
    try {
        workspace = await fetchJson<CanvasWorkspaceDTO>(`${mockTutorialRoot(resolvedTutorialId)}/workspace.json`)
    } catch {
        throw new Error('\u8be5\u6559\u7a0b\u6682\u672a\u51c6\u5907\u64ad\u653e\u6570\u636e')
    }
    const merged = mergeWorkspaceState(resolvedTutorialId, workspace)
    const tutorialSource = await fetchText(merged.source.url)
    return adaptCanvasWorkspace(merged, tutorialSource)
}

export async function getMockCanvasComments(
    tutorialId: string | number,
    page = 1,
    size = 20,
): Promise<CanvasCommentPage> {
    const resolvedTutorialId = resolveMockTutorialId(tutorialId)
    const base = await fetchJson<PageResponse<CanvasCommentDTO>>(`${mockTutorialRoot(resolvedTutorialId)}/comments.json`)
    const localItems = (readStorage(commentsKey(resolvedTutorialId)) as CanvasCommentDTO[] | null) ?? []
    const normalizedBase = base.items.map(updateCommentReplyCounts)
    const dtoPage: PageResponse<CanvasCommentDTO> = {
        ...base,
        items: [...localItems, ...normalizedBase],
        page,
        size,
        total: base.total + localItems.filter((item) => !item.parentId).length,
        hasNext: false,
    }
    const adapted = adaptCanvasCommentPage(dtoPage, resolvedTutorialId)
    const localReplies = adapted.items.filter((item) => item.parentId && item.rootId)
    let items = adapted.items.filter((item) => !item.parentId)
    for (const reply of localReplies) {
        items = appendReply(items, reply.rootId ?? reply.parentId ?? '', reply)
    }

    return {
        ...adapted,
        items,
        total: items.length,
        hasNext: false,
        hasMore: false,
    }
}

export async function getMockCanvasMyNote(tutorialId: string | number): Promise<CanvasNote | null> {
    const stored = readStorage(noteKey(resolveMockTutorialId(tutorialId))) as CanvasNote | null
    if (stored) return stored

    try {
        return await fetchJson<CanvasNote | null>(`${mockTutorialRoot(tutorialId)}/my-note.json`)
    } catch {
        return null
    }
}

export function saveMockCanvasMyNote(
    tutorialId: string | number,
    input: { content: string; contentType: CanvasNoteContentType },
): Promise<CanvasNote> {
    const note: CanvasNote = {
        id: `note-${String(resolveMockTutorialId(tutorialId))}`,
        tutorialId: resolveMockTutorialId(tutorialId),
        content: input.content,
        contentType: input.contentType,
        updatedAt: new Date().toISOString(),
    }
    writeStorage(noteKey(resolveMockTutorialId(tutorialId)), note)
    return Promise.resolve(note)
}

export async function createMockCanvasComment(
    tutorialId: string | number,
    input: { content: string; parentId?: string | number | null; rootId?: string | number | null },
): Promise<CanvasCommentItem> {
    const page = await getMockCanvasComments(tutorialId)
    const createdAt = new Date().toISOString()
    const rootId = input.parentId ? input.rootId ?? findRootId(page.items, input.parentId) ?? input.parentId : null
    const dto: CanvasCommentDTO = {
        id: `local-comment-${String(Date.now())}`,
        parentId: input.parentId ?? null,
        content: input.content,
        author: CURRENT_USER,
        createdAt,
        replyCount: 0,
        replies: [],
    }
    const [item] = adaptCanvasCommentPage(
        { items: [dto], page: 1, size: 1, total: 1, hasNext: false },
        resolveMockTutorialId(tutorialId),
    ).items
    if (!item) {
        throw new Error('Comment response is empty')
    }
    const localItems = (readStorage(commentsKey(resolveMockTutorialId(tutorialId))) as CanvasCommentDTO[] | null) ?? []
    writeStorage(commentsKey(resolveMockTutorialId(tutorialId)), [{ ...dto, parentId: input.parentId ?? null }, ...localItems])
    return { ...item, rootId }
}

export function reportMockCanvasProgress(
    tutorialId: string | number,
    input: { lastPositionMs: number; progressPercent: number; currentStepIndex?: number | null },
): Promise<CanvasProgressDTO> {
    const progress: CanvasProgressDTO = {
        tutorialId: resolveMockTutorialId(tutorialId),
        lastPositionMs: Math.max(0, Math.round(input.lastPositionMs)),
        progressPercent: Math.min(Math.max(input.progressPercent, 0), 1),
        currentStepIndex: input.currentStepIndex ?? null,
        updatedAt: new Date().toISOString(),
    }
    writeStorage(progressKey(resolveMockTutorialId(tutorialId)), progress)
    return Promise.resolve(progress)
}

export async function likeMockCanvasTutorial(
    tutorialId: string | number,
): Promise<{ tutorialId: string | number; liked: true; likeCount: number }> {
    const workspace = await getMockCanvasWorkspace(tutorialId)
    const baseLiked = workspace.viewerState?.liked ?? false
    const likeCount = Math.max(0, workspace.tutorial.stats.likeCount + (baseLiked ? 0 : 1))
    const nextState = { ...(workspace.viewerState ?? defaultViewerState()), liked: true }
    writeStorage(viewerStateKey(resolveMockTutorialId(tutorialId)), nextState)
    return { tutorialId: resolveMockTutorialId(tutorialId), liked: true, likeCount }
}

export async function unlikeMockCanvasTutorial(
    tutorialId: string | number,
): Promise<{ tutorialId: string | number; liked: false; likeCount: number }> {
    const workspace = await getMockCanvasWorkspace(tutorialId)
    const baseLiked = workspace.viewerState?.liked ?? false
    const likeCount = Math.max(0, workspace.tutorial.stats.likeCount + (baseLiked ? -1 : 0))
    const nextState = { ...(workspace.viewerState ?? defaultViewerState()), liked: false }
    writeStorage(viewerStateKey(resolveMockTutorialId(tutorialId)), nextState)
    return { tutorialId: resolveMockTutorialId(tutorialId), liked: false, likeCount }
}

export async function saveMockCanvasTutorial(
    tutorialId: string | number,
): Promise<{ tutorialId: string | number; saved: true; saveCount: number }> {
    const workspace = await getMockCanvasWorkspace(tutorialId)
    const baseSaved = workspace.viewerState?.saved ?? false
    const saveCount = Math.max(0, workspace.tutorial.stats.saveCount + (baseSaved ? 0 : 1))
    const nextState = { ...(workspace.viewerState ?? defaultViewerState()), saved: true }
    writeStorage(viewerStateKey(resolveMockTutorialId(tutorialId)), nextState)
    return { tutorialId: resolveMockTutorialId(tutorialId), saved: true, saveCount }
}

export async function unsaveMockCanvasTutorial(
    tutorialId: string | number,
): Promise<{ tutorialId: string | number; saved: false; saveCount: number }> {
    const workspace = await getMockCanvasWorkspace(tutorialId)
    const baseSaved = workspace.viewerState?.saved ?? false
    const saveCount = Math.max(0, workspace.tutorial.stats.saveCount + (baseSaved ? -1 : 0))
    const nextState = { ...(workspace.viewerState ?? defaultViewerState()), saved: false }
    writeStorage(viewerStateKey(resolveMockTutorialId(tutorialId)), nextState)
    return { tutorialId: resolveMockTutorialId(tutorialId), saved: false, saveCount }
}

export async function followMockCanvasAuthor(
    userId: string | number,
): Promise<{ userId: string | number; followed: true; followerCount: number }> {
    const workspace = await getMockCanvasWorkspace(DEFAULT_TUTORIAL_ID)
    const baseFollowed = workspace.author.followed ?? false
    const followerCount = Math.max(0, (workspace.author.followerCount ?? 0) + (baseFollowed ? 0 : 1))
    writeStorage(authorStateKey(userId), { followed: true, followerCount })
    return { userId, followed: true, followerCount }
}

export async function unfollowMockCanvasAuthor(
    userId: string | number,
): Promise<{ userId: string | number; followed: false; followerCount: number }> {
    const workspace = await getMockCanvasWorkspace(DEFAULT_TUTORIAL_ID)
    const baseFollowed = workspace.author.followed ?? false
    const followerCount = Math.max(0, (workspace.author.followerCount ?? 0) + (baseFollowed ? -1 : 0))
    writeStorage(authorStateKey(userId), { followed: false, followerCount })
    return { userId, followed: false, followerCount }
}

function defaultViewerState() {
    return {
        liked: false,
        saved: false,
        lastPositionMs: 0,
        progressPercent: 0,
        currentStepIndex: null,
        favorited: false,
        subscribed: false,
    }
}
