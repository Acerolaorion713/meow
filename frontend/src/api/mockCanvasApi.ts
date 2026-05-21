import type {
    CanvasAuthorSummary,
    CanvasCommentItem,
    CanvasCommentPage,
    CanvasNote,
    CanvasNoteContentType,
    CanvasViewerState,
    CanvasWorkspaceData,
} from '@/types/canvas'

interface ApiEnvelope<T> {
    code: number
    message: string
    data: T
}

type WorkspacePayload = Omit<CanvasWorkspaceData, 'tutorialSource'> & {
    tutorialSource?: string
    tutorialSourceUrl?: string
}

const MOCK_ROOT = '/mock/canvas'
const DEFAULT_TUTORIAL_ID = 101
const CURRENT_USER = {
    id: 'mock-current-user',
    nickname: '我',
    avatarUrl: null,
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

function authorStateKey(authorId: string | number): string {
    return `meow:canvas:author-state:${String(authorId)}`
}

async function fetchJson<T>(url: string): Promise<T> {
    const response = await fetch(url)
    if (!response.ok) {
        throw new Error(`${url} 加载失败 (${String(response.status)})`)
    }

    const body = (await response.json()) as ApiEnvelope<T>
    if (body.code !== 0) {
        throw new Error(body.message || `${url} 请求失败`)
    }
    return body.data
}

async function fetchText(url: string): Promise<string> {
    const response = await fetch(url)
    if (!response.ok) {
        throw new Error(`${url} 加载失败 (${String(response.status)})`)
    }
    return response.text()
}

function readStorage<T>(key: string): T | null {
    try {
        const raw = localStorage.getItem(key)
        return raw ? (JSON.parse(raw) as T) : null
    } catch {
        return null
    }
}

function writeStorage<T>(key: string, value: T): void {
    localStorage.setItem(key, JSON.stringify(value))
}

function mergeViewerState(
    tutorialId: string | number,
    base: CanvasViewerState | null,
): CanvasViewerState | null {
    const stored = readStorage<Partial<CanvasViewerState>>(viewerStateKey(tutorialId))
    if (!base && !stored) return null
    return {
        liked: stored?.liked ?? base?.liked ?? false,
        favorited: stored?.favorited ?? base?.favorited ?? false,
        subscribed: stored?.subscribed ?? base?.subscribed ?? false,
    }
}

function updateCommentReplyCounts(comment: CanvasCommentItem): CanvasCommentItem {
    const replies = (comment.replies ?? []).map(updateCommentReplyCounts)
    return {
        ...comment,
        replies,
        replyCount: replies.length,
    }
}

function findRootId(items: CanvasCommentItem[], parentId: string | number): string | number | null {
    for (const item of items) {
        if (String(item.id) === String(parentId)) return item.id
        for (const reply of item.replies ?? []) {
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
        return updateCommentReplyCounts({
            ...item,
            replies: [...(item.replies ?? []), reply],
        })
    })
}

function resolveMockTutorialId(tutorialId: string | number): string | number {
    return tutorialId || DEFAULT_TUTORIAL_ID
}

export async function getMockCanvasWorkspace(tutorialId: string | number): Promise<CanvasWorkspaceData> {
    const data = await fetchJson<WorkspacePayload>(`${MOCK_ROOT}/workspace.json`)
    const tutorialSource =
        data.tutorialSource ?? (data.tutorialSourceUrl ? await fetchText(data.tutorialSourceUrl) : '')
    const viewerState = mergeViewerState(resolveMockTutorialId(tutorialId), data.viewerState)
    const authorState = readStorage<Pick<CanvasAuthorSummary, 'subscribed' | 'subscriberCount'>>(
        authorStateKey(data.author.id),
    )

    return {
        ...data,
        author: {
            ...data.author,
            subscribed: authorState?.subscribed ?? viewerState?.subscribed ?? data.author.subscribed,
            subscriberCount: authorState?.subscriberCount ?? data.author.subscriberCount,
        },
        viewerState,
        tutorialSource,
    }
}

export async function getMockCanvasComments(
    tutorialId: string | number,
    page = 1,
    size = 20,
): Promise<CanvasCommentPage> {
    const base = await fetchJson<CanvasCommentPage>(`${MOCK_ROOT}/comments.json`)
    const localItems = readStorage<CanvasCommentItem[]>(commentsKey(resolveMockTutorialId(tutorialId))) ?? []
    const localRootItems = localItems.filter((item) => !item.parentId)
    const localReplies = localItems.filter((item) => item.parentId && item.rootId)
    let items = [...localRootItems, ...base.items].map(updateCommentReplyCounts)
    for (const reply of localReplies) {
        items = appendReply(items, reply.rootId ?? reply.parentId ?? '', reply)
    }

    return {
        items,
        page,
        size,
        total: items.length,
        hasMore: false,
    }
}

export async function getMockCanvasMyNote(tutorialId: string | number): Promise<CanvasNote | null> {
    const stored = readStorage<CanvasNote>(noteKey(resolveMockTutorialId(tutorialId)))
    if (stored) return stored

    return fetchJson<CanvasNote | null>(`${MOCK_ROOT}/my-note.json`)
}

export async function saveMockCanvasMyNote(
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
    return note
}

export async function createMockCanvasComment(
    tutorialId: string | number,
    input: { content: string; parentId?: string | number | null; rootId?: string | number | null },
): Promise<CanvasCommentItem> {
    const page = await getMockCanvasComments(tutorialId)
    const createdAt = new Date().toISOString()
    const rootId = input.parentId ? input.rootId ?? findRootId(page.items, input.parentId) ?? input.parentId : null
    const comment: CanvasCommentItem = {
        id: `local-comment-${String(Date.now())}`,
        tutorialId: resolveMockTutorialId(tutorialId),
        parentId: input.parentId ?? null,
        rootId,
        content: input.content,
        author: CURRENT_USER,
        createdAt,
        updatedAt: createdAt,
        likeCount: 0,
        liked: false,
        replyCount: 0,
        replies: [],
    }

    const localItems = readStorage<CanvasCommentItem[]>(commentsKey(resolveMockTutorialId(tutorialId))) ?? []
    writeStorage(commentsKey(resolveMockTutorialId(tutorialId)), [comment, ...localItems])
    return comment
}

export async function toggleMockCanvasLike(
    tutorialId: string | number,
    liked: boolean,
): Promise<{ liked: boolean; likeCount: number }> {
    const workspace = await getMockCanvasWorkspace(tutorialId)
    const baseLiked = workspace.viewerState?.liked ?? false
    const baseCount = workspace.tutorial.stats.likeCount
    const likeCount = Math.max(0, baseCount + (liked === baseLiked ? 0 : liked ? 1 : -1))
    const nextState = { ...(workspace.viewerState ?? { liked: false, favorited: false, subscribed: false }), liked }
    writeStorage(viewerStateKey(resolveMockTutorialId(tutorialId)), nextState)
    return { liked, likeCount }
}

export async function toggleMockCanvasFavorite(
    tutorialId: string | number,
    favorited: boolean,
): Promise<{ favorited: boolean; favoriteCount: number }> {
    const workspace = await getMockCanvasWorkspace(tutorialId)
    const baseFavorited = workspace.viewerState?.favorited ?? false
    const baseCount = workspace.tutorial.stats.favoriteCount
    const favoriteCount = Math.max(0, baseCount + (favorited === baseFavorited ? 0 : favorited ? 1 : -1))
    const nextState = {
        ...(workspace.viewerState ?? { liked: false, favorited: false, subscribed: false }),
        favorited,
    }
    writeStorage(viewerStateKey(resolveMockTutorialId(tutorialId)), nextState)
    return { favorited, favoriteCount }
}

export async function toggleMockCanvasSubscribe(
    authorId: string | number,
    subscribed: boolean,
): Promise<{ subscribed: boolean; subscriberCount: number }> {
    const workspace = await getMockCanvasWorkspace(DEFAULT_TUTORIAL_ID)
    const baseSubscribed = workspace.author.subscribed ?? false
    const baseCount = workspace.author.subscriberCount ?? 0
    const subscriberCount = Math.max(0, baseCount + (subscribed === baseSubscribed ? 0 : subscribed ? 1 : -1))
    writeStorage(authorStateKey(authorId), { subscribed, subscriberCount })
    return { subscribed, subscriberCount }
}
