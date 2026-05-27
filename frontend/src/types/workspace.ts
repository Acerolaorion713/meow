import type { CanvasResourceRefDTO, CanvasViewerStateDTO } from '@/types/canvas'

export interface WorkspaceDTO {
    tutorial: {
        id: number | string
        title: string
        summary?: string | null
        cover?: { id?: number | string; resourceId?: number | string; url: string } | null
        durationMs?: number | null
        status?: string
        reviewStatus?: string
        publishedAt?: string | null
        stats?: {
            viewCount?: number
            likeCount?: number
            commentCount?: number
            saveCount?: number
        }
    }
    video?: {
        id: number | string
        resourceId?: number | string
        status?: string
        playbackType?: string
        playbackUrl?: string | null
        posterUrl?: string | null
        durationMs?: number | null
        tracks?: {
            language?: string
            srclang?: string
            label?: string | null
            kind?: string
            src?: string
            url: string
            format?: string
            default?: boolean
        }[]
    } | null
    source?: {
        resourceId?: number | string
        url?: string | null
        format?: string
        contentType?: string
        sizeBytes?: number
        sha256?: string
        updatedAt?: string
    } | null
    author?: {
        id: number | string
        nickname: string
        avatar: CanvasResourceRefDTO | null
        followerCount?: number | null
        followed?: boolean | null
    } | null
    viewerState?: CanvasViewerStateDTO | null
}

export interface WorkspaceSourceLoadResult {
    available: boolean
    text: string
    error: 'SOURCE_UNAVAILABLE' | 'SOURCE_FETCH_FAILED' | null
}
