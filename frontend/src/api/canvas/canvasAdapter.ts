/**
 * @deprecated
 * Compatibility layer for legacy page, store, and composable imports.
 * New code should use src/api/*Api.ts facades.
 * This file should not choose mock/real mode or read public/mock directly.
 */
import type {
    CanvasCommentDTO,
    CanvasCommentItem,
    CanvasCommentPage,
    CanvasSubtitleTrack,
    CanvasWorkspaceDTO,
    CanvasWorkspaceViewModel,
    PageResponse,
} from '@/types/canvas'

export function adaptCanvasWorkspace(
    dto: CanvasWorkspaceDTO,
    tutorialSource: string,
): CanvasWorkspaceViewModel {
    const playerTracks: CanvasSubtitleTrack[] = dto.video.tracks.map((track) => ({
        kind: track.kind,
        label: track.label,
        srclang: track.srclang,
        src: track.url,
        format: track.format,
        default: track.default,
    }))
    const saved = dto.viewerState?.saved ?? false
    const followed = dto.author.followed

    return {
        tutorial: {
            ...dto.tutorial,
            coverUrl: dto.tutorial.cover?.url ?? null,
            stats: {
                ...dto.tutorial.stats,
                favoriteCount: dto.tutorial.stats.saveCount,
                shareCount: 0,
            },
        },
        author: {
            ...dto.author,
            avatarUrl: dto.author.avatar?.url ?? null,
            followerCount: dto.author.followerCount,
            followed,
            subscriberCount: dto.author.followerCount,
            subscribed: followed,
        },
        video: {
            ...dto.video,
            tracks: dto.video.tracks,
            subtitles: playerTracks,
        },
        source: dto.source,
        tutorialSource,
        playerTracks,
        viewerState: dto.viewerState
            ? {
                  ...dto.viewerState,
                  favorited: saved,
                  subscribed: followed,
              }
            : null,
        progress: dto.viewerState
            ? {
                  lastPositionMs: dto.viewerState.lastPositionMs,
                  progressPercent: dto.viewerState.progressPercent,
                  currentStepIndex: dto.viewerState.currentStepIndex,
                  currentTimeMs: dto.viewerState.lastPositionMs,
                  lastStepIndex: dto.viewerState.currentStepIndex ?? undefined,
                  updatedAt: null,
              }
            : null,
    }
}

export function adaptCanvasComment(dto: CanvasCommentDTO, tutorialId: string | number): CanvasCommentItem {
    return {
        id: dto.id,
        tutorialId,
        parentId: dto.parentId,
        rootId: dto.parentId,
        content: dto.content,
        author: {
            ...dto.author,
            avatarUrl: dto.author.avatar?.url ?? null,
        },
        createdAt: dto.createdAt,
        likeCount: 0,
        liked: false,
        replyCount: dto.replyCount,
        replies: dto.replies.map((reply) => ({
            ...adaptCanvasComment(reply, tutorialId),
            rootId: dto.parentId ?? dto.id,
        })),
    }
}

export function adaptCanvasCommentPage(
    page: PageResponse<CanvasCommentDTO>,
    tutorialId: string | number,
): CanvasCommentPage {
    return {
        items: page.items.map((item) => adaptCanvasComment(item, tutorialId)),
        page: page.page,
        size: page.size,
        total: page.total,
        hasNext: page.hasNext,
        hasMore: page.hasNext,
    }
}
