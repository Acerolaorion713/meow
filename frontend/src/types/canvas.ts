export interface ApiResponse<T> {
    code: number
    message: string
    data: T | null
}

export interface PageResponse<T> {
    items: T[]
    page: number
    size: number
    total: number
    hasNext: boolean
}

export interface CanvasResourceRefDTO {
    resourceId: number | string
    url: string
}

export interface CanvasTutorialStatsDTO {
    viewCount: number
    likeCount: number
    commentCount: number
    saveCount: number
}

export interface CanvasWorkspaceDTO {
    tutorial: {
        id: number | string
        title: string
        summary: string
        cover: CanvasResourceRefDTO | null
        durationMs: number
        publishedAt: string
        stats: CanvasTutorialStatsDTO
    }
    author: {
        id: number | string
        nickname: string
        avatar: CanvasResourceRefDTO | null
        followerCount: number
        followed: boolean
    }
    video: {
        id: number | string
        resourceId: number | string
        playbackType: 'MP4' | 'HLS'
        playbackUrl: string
        posterUrl: string | null
        durationMs: number
        tracks: CanvasVideoTrackDTO[]
    }
    source: {
        resourceId: number | string
        url: string
        contentType: string
        sha256?: string
        updatedAt: string
    }
    viewerState: CanvasViewerStateDTO | null
}

export interface CanvasVideoTrackDTO {
    kind: 'subtitles' | 'captions'
    label: string
    srclang: string
    url: string
    format: 'VTT' | 'SRT'
    default: boolean
}

export interface CanvasViewerStateDTO {
    liked: boolean
    saved: boolean
    lastPositionMs: number
    progressPercent: number
    currentStepIndex: number | null
}

export interface CanvasProgressDTO {
    tutorialId?: number | string
    lastPositionMs: number
    progressPercent: number
    currentStepIndex: number | null
    updatedAt?: string
}

export interface CanvasCommentDTO {
    id: number | string
    content: string
    createdAt: string
    parentId: number | string | null
    replyCount: number
    author: {
        id: number | string
        nickname: string
        avatar: CanvasResourceRefDTO | null
    }
    replies: CanvasCommentDTO[]
}

export interface CanvasTutorialSummary {
    id: number | string
    title: string
    summary: string
    cover?: CanvasResourceRefDTO | null
    coverUrl?: string | null
    durationMs?: number
    difficulty?: string
    tags?: string[]
    publishedAt?: string
    updatedAt?: string
    stats: CanvasTutorialStats
}

export interface CanvasTutorialStats extends CanvasTutorialStatsDTO {
    favoriteCount: number
    shareCount: number
}

export interface CanvasAuthorSummary {
    id: number | string
    nickname: string
    avatar?: CanvasResourceRefDTO | null
    avatarUrl?: string | null
    bio?: string
    followerCount?: number
    followed?: boolean
    subscriberCount?: number
    subscribed?: boolean
}

export interface CanvasVideoPlayback {
    id: number | string
    resourceId?: number | string
    playbackType: 'MP4' | 'HLS'
    playbackUrl: string
    posterUrl?: string | null
    durationMs?: number
    tracks?: CanvasVideoTrackDTO[]
    subtitles?: CanvasSubtitleTrack[]
}

export interface CanvasSubtitleTrack {
    kind?: 'subtitles' | 'captions'
    label: string
    srclang: string
    src: string
    format: 'VTT' | 'SRT'
    default?: boolean
}

export interface CanvasViewerState extends CanvasViewerStateDTO {
    favorited: boolean
    subscribed: boolean
}

export interface CanvasProgress {
    lastPositionMs: number
    progressPercent: number
    currentStepIndex?: number | null
    currentTimeMs: number
    lastStepIndex?: number
    updatedAt?: string | null
}

export interface CanvasWorkspaceViewModel {
    tutorial: CanvasTutorialSummary
    author: CanvasAuthorSummary
    video: CanvasVideoPlayback
    source: CanvasWorkspaceDTO['source']
    tutorialSource: string
    playerTracks: CanvasSubtitleTrack[]
    viewerState: CanvasViewerState | null
    progress?: CanvasProgress | null
}

export type CanvasWorkspaceData = CanvasWorkspaceViewModel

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
    avatar?: CanvasResourceRefDTO | null
    avatarUrl?: string | null
}

export interface CanvasCommentItem {
    id: number | string
    tutorialId?: number | string
    parentId: number | string | null
    rootId?: number | string | null
    content: string
    author: CanvasCommentAuthor
    createdAt: string
    updatedAt?: string
    likeCount: number
    liked?: boolean
    replyCount: number
    replies: CanvasCommentItem[]
}

export interface CanvasCommentPage extends PageResponse<CanvasCommentItem> {
    hasMore: boolean
}

export type CanvasNoteContentType = CanvasNote['contentType']
