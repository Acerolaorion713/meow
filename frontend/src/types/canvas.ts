export interface CanvasWorkspaceData {
    tutorial: CanvasTutorialSummary
    author: CanvasAuthorSummary
    video: CanvasVideoPlayback
    tutorialSource: string
    viewerState: CanvasViewerState | null
    progress?: CanvasProgress | null
}

export interface CanvasTutorialSummary {
    id: number | string
    title: string
    summary: string
    coverUrl?: string | null
    durationMs?: number
    difficulty?: string
    tags?: string[]
    publishedAt?: string
    updatedAt?: string
    stats: CanvasTutorialStats
}

export interface CanvasTutorialStats {
    viewCount: number
    likeCount: number
    favoriteCount: number
    commentCount: number
    shareCount: number
}

export interface CanvasAuthorSummary {
    id: number | string
    nickname: string
    avatarUrl?: string | null
    bio?: string
    subscriberCount?: number
    subscribed?: boolean
}

export interface CanvasVideoPlayback {
    id: number | string
    playbackType: 'MP4' | 'HLS'
    playbackUrl: string
    posterUrl?: string | null
    durationMs?: number
    subtitles?: CanvasSubtitleTrack[]
}

export interface CanvasSubtitleTrack {
    label: string
    srclang: string
    src: string
    format: 'VTT' | 'SRT'
    default?: boolean
}

export interface CanvasViewerState {
    liked: boolean
    favorited: boolean
    subscribed: boolean
}

export interface CanvasProgress {
    currentTimeMs: number
    lastStepIndex?: number
    updatedAt?: string | null
}

export interface CanvasNote {
    id: number | string
    tutorialId: number | string
    content: string
    contentType: 'MARKDOWN' | 'HTML' | 'TEXT'
    updatedAt: string
}

export interface CanvasCommentAuthor {
    id: number | string
    nickname: string
    avatarUrl?: string | null
}

export interface CanvasCommentItem {
    id: number | string
    tutorialId: number | string
    parentId?: number | string | null
    rootId?: number | string | null
    content: string
    author: CanvasCommentAuthor
    createdAt: string
    updatedAt?: string
    likeCount: number
    liked?: boolean
    replyCount: number
    replies?: CanvasCommentItem[]
}

export interface CanvasCommentPage {
    items: CanvasCommentItem[]
    page: number
    size: number
    total: number
    hasMore: boolean
}

export type CanvasNoteContentType = CanvasNote['contentType']
