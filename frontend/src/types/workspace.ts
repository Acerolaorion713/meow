import type { CanvasWorkspaceDTO } from '@/types/canvas'

export type WorkspaceDTO = Partial<CanvasWorkspaceDTO> & {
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
        playbackType: 'MP4' | 'HLS' | string
        playbackUrl?: string | null
        posterUrl?: string | null
        durationMs?: number | null
        tracks?: {
            language?: string
            label?: string | null
            kind?: string
            url: string
            format?: 'VTT' | 'SRT' | string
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
    author?: CanvasWorkspaceDTO['author'] | null
    viewerState?: CanvasWorkspaceDTO['viewerState'] | null
}

export interface WorkspaceSourceLoadResult {
    available: boolean
    text: string
    error: 'SOURCE_UNAVAILABLE' | 'SOURCE_FETCH_FAILED' | null
}
