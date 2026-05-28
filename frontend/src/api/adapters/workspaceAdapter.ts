import type { CanvasSubtitleTrack, CanvasWorkspaceViewModel } from '@/types/canvas'
import type { WorkspaceDTO, WorkspaceSourceLoadResult } from '@/types/workspace'
import { API_BASE_URL } from '@/api/env'

const EMPTY_STATS = {
    viewCount: 0,
    likeCount: 0,
    commentCount: 0,
    saveCount: 0,
}

function fieldString(value: unknown): string | undefined {
    return typeof value === 'string' && value.trim() ? value : undefined
}

function resolveMediaUrl(url?: string | null): string {
    if (!url) return ''
    if (url.startsWith('http://') || url.startsWith('https://')) return url
    if (url.startsWith('/mock/')) return url

    if (url.startsWith('/file/')) {
        const apiBaseUrl = typeof API_BASE_URL === 'string' ? API_BASE_URL : ''
        return apiBaseUrl + url
    }

    return url
}

function toHtmlTrack(track: NonNullable<NonNullable<WorkspaceDTO['video']>['tracks']>[number], index: number): CanvasSubtitleTrack {
    const kindValue = track.kind ?? ''
    const language = fieldString('language' in track ? track.language : track.srclang)
    const rawUrl = fieldString('src' in track ? track.src : track.url) ?? fieldString('vttUrl' in track ? track.vttUrl : undefined)
    const url = resolveMediaUrl(rawUrl)
    const kind = kindValue === 'CAPTION' || kindValue === 'captions' ? 'captions' : 'subtitles'
    return {
        kind,
        label: track.label ?? language ?? `Track ${String(index + 1)}`,
        srclang: language ?? 'und',
        src: url,
        format: track.format === 'SRT' ? 'SRT' : 'VTT',
        default: track.default ?? index === 0,
    }
}

export async function loadWorkspaceSource(source: WorkspaceDTO['source']): Promise<WorkspaceSourceLoadResult> {
    if (!source?.url) {
        return { available: false, text: '', error: 'SOURCE_UNAVAILABLE' }
    }

    const response = await fetch(source.url)
    if (!response.ok) {
        return { available: false, text: '', error: 'SOURCE_FETCH_FAILED' }
    }

    return { available: true, text: await response.text(), error: null }
}

export function adaptWorkspace(dto: WorkspaceDTO, sourceText: string): CanvasWorkspaceViewModel {
    const stats = { ...EMPTY_STATS, ...dto.tutorial.stats }
    const author = dto.author ?? {
        id: 0,
        nickname: 'Unknown',
        avatar: null,
        followerCount: 0,
        followed: false,
    }
    const video = dto.video
    const tracks = video?.tracks ?? []
    const playerTracks = tracks.map(toHtmlTrack)
    const playbackUrl = video?.status === 'READY' ? resolveMediaUrl(video.playbackUrl) : ''
    const posterUrl = resolveMediaUrl(video?.posterUrl ?? dto.tutorial.cover?.url)
    const saved = dto.viewerState?.saved ?? false
    const followed = author.followed ?? false

    return {
        tutorial: {
            id: dto.tutorial.id,
            title: dto.tutorial.title,
            summary: dto.tutorial.summary ?? '',
            cover: dto.tutorial.cover?.url
                ? { resourceId: dto.tutorial.cover.resourceId ?? dto.tutorial.cover.id ?? 0, url: dto.tutorial.cover.url }
                : null,
            coverUrl: dto.tutorial.cover?.url ?? null,
            durationMs: dto.tutorial.durationMs ?? undefined,
            publishedAt: dto.tutorial.publishedAt ?? undefined,
            stats: {
                ...stats,
                favoriteCount: stats.saveCount,
                shareCount: 0,
            },
        },
        author: {
            ...author,
            avatarUrl: author.avatar?.url ?? null,
            followerCount: author.followerCount ?? 0,
            followed,
            subscriberCount: author.followerCount ?? 0,
            subscribed: followed,
        },
        video: {
            id: video?.id ?? `pending-${String(dto.tutorial.id)}`,
            resourceId: video?.resourceId,
            playbackType: video?.playbackType === 'HLS' ? 'HLS' : 'MP4',
            playbackUrl,
            posterUrl: posterUrl || null,
            durationMs: video?.durationMs ?? dto.tutorial.durationMs ?? undefined,
            tracks: tracks.map((track) => {
                const kindValue = track.kind ?? ''
                const language = fieldString('language' in track ? track.language : track.srclang)
                const rawUrl = fieldString('src' in track ? track.src : track.url) ?? fieldString('vttUrl' in track ? track.vttUrl : undefined)
                const url = resolveMediaUrl(rawUrl)
                return {
                    kind: kindValue === 'CAPTION' ? 'captions' : 'subtitles',
                    label: track.label ?? language ?? 'Subtitle',
                    srclang: language ?? 'und',
                    url,
                    format: track.format === 'SRT' ? 'SRT' : 'VTT',
                    default: track.default ?? false,
                }
            }),
            subtitles: playerTracks,
        },
        source: {
            resourceId: dto.source?.resourceId ?? 0,
            url: dto.source?.url ?? '',
            contentType: dto.source?.contentType ?? 'text/markdown',
            sha256: dto.source?.sha256,
            updatedAt: dto.source?.updatedAt ?? '',
        },
        tutorialSource: sourceText,
        playerTracks,
        viewerState: {
            liked: dto.viewerState?.liked ?? false,
            saved,
            lastPositionMs: dto.viewerState?.lastPositionMs ?? 0,
            progressPercent: dto.viewerState?.progressPercent ?? 0,
            currentStepIndex: dto.viewerState?.currentStepIndex ?? null,
            favorited: saved,
            subscribed: followed,
        },
        progress: {
            lastPositionMs: dto.viewerState?.lastPositionMs ?? 0,
            progressPercent: dto.viewerState?.progressPercent ?? 0,
            currentStepIndex: dto.viewerState?.currentStepIndex ?? null,
            currentTimeMs: dto.viewerState?.lastPositionMs ?? 0,
            lastStepIndex: dto.viewerState?.currentStepIndex ?? undefined,
            updatedAt: null,
        },
    }
}
