import type {
    ContinueLearningDTO,
    ContinueLearningViewModel,
    HomeCommunitiesDTO,
    HomeCommunitiesViewModel,
    HomeCommunityDTO,
    HomeCommunityViewModel,
    HomeTutorialDTO,
    HomeTutorialViewModel,
    PageResponse,
} from '@/types/home'
import {
    formatCompactNumber,
    formatDuration,
    formatGrowthLabel,
    formatMemberLabel,
    formatPublishedLabel,
    formatViewLabel,
} from '@/utils/format'
import { resolveFileUrl } from '@/utils/fileUrl'

const FALLBACK_COVER_URL = '/assets/placeholders/cover.svg'
const FALLBACK_AVATAR_URL = '/assets/placeholders/avatar.svg'
const FALLBACK_COMMUNITY_URL = '/assets/placeholders/community.svg'
const COMMUNITY_TONES = ['primary', 'secondary', 'info', 'warning', 'amber']

function communityInitial(name: string): string {
    return (name.trim().charAt(0) || 'C').toUpperCase()
}

function inferCategory(dto: HomeTutorialDTO): string {
    const text = `${dto.title} ${dto.summary}`.toLowerCase()
    if (text.includes('figma') || text.includes('design') || text.includes('ui/ux')) return 'Design'
    if (text.includes('bake') || text.includes('cake') || text.includes('kitchen')) return 'Baking'
    if (text.includes('wood')) return 'Woodwork'
    if (text.includes('music') || text.includes('theory') || text.includes('chord')) return 'Music'
    if (text.includes('react') || text.includes('node') || text.includes('typescript') || text.includes('code')) {
        return 'Code'
    }
    return 'Tutorial'
}

function formatOptionalDuration(durationMs: number | null | undefined): string {
    return typeof durationMs === 'number' && durationMs > 0 ? formatDuration(durationMs) : ''
}

function tutorialCoverUrl(dto: Pick<HomeTutorialDTO, 'cover' | 'coverUrl' | 'posterUrl' | 'primaryVideo'>): string {
    const url = dto.cover?.url ?? dto.coverUrl ?? dto.posterUrl ?? dto.primaryVideo?.posterUrl
    return url ? resolveFileUrl(url) : FALLBACK_COVER_URL
}

export function adaptHomeTutorial(dto: HomeTutorialDTO): HomeTutorialViewModel {
    const thumbnailUrl = tutorialCoverUrl(dto)
    const durationLabel = formatOptionalDuration(dto.durationMs)
    const publishedLabel = formatPublishedLabel(dto.publishedAt)
    const viewLabel = formatViewLabel(dto.stats.viewCount)

    return {
        id: dto.id,
        title: dto.title,
        summary: dto.summary,
        thumbnailUrl,
        durationMs: dto.durationMs,
        durationLabel,
        publishedAt: dto.publishedAt,
        publishedLabel,
        authorId: dto.author.id,
        authorName: dto.author.nickname,
        authorAvatarUrl: dto.author.avatar?.url ? resolveFileUrl(dto.author.avatar.url) : FALLBACK_AVATAR_URL,
        viewCount: dto.stats.viewCount,
        likeCount: dto.stats.likeCount,
        commentCount: dto.stats.commentCount,
        saveCount: dto.stats.saveCount,
        viewLabel,
        liked: dto.viewerState?.liked ?? false,
        saved: dto.viewerState?.saved ?? false,
        category: inferCategory(dto),
        thumbnail: thumbnailUrl,
        duration: durationLabel,
        channel: dto.author.nickname,
        channelAvatar: dto.author.avatar?.url ? resolveFileUrl(dto.author.avatar.url) : FALLBACK_AVATAR_URL,
        views: viewLabel,
        likes: formatCompactNumber(dto.stats.likeCount),
        comments: formatCompactNumber(dto.stats.commentCount),
    }
}

export function adaptHomeTutorialPage(page: PageResponse<HomeTutorialDTO>): PageResponse<HomeTutorialViewModel> {
    return {
        items: page.items.map(adaptHomeTutorial),
        page: page.page,
        size: page.size,
        total: page.total,
        hasNext: page.hasNext,
    }
}

export function adaptContinueLearning(dto: ContinueLearningDTO | null): ContinueLearningViewModel | null {
    if (!dto) return null

    return {
        tutorialId: dto.tutorialId,
        title: dto.title,
        summary: dto.summary,
        thumbnailUrl: tutorialCoverUrl(dto),
        durationMs: dto.durationMs,
        durationLabel: formatOptionalDuration(dto.durationMs),
        lastPositionMs: dto.lastPositionMs,
        lastPositionLabel: formatDuration(dto.lastPositionMs),
        progressPercent: dto.progressPercent,
        progressValue: Math.round(Math.min(Math.max(dto.progressPercent, 0), 1) * 100),
        currentStepIndex: dto.currentStepIndex,
        currentStepLabel: dto.currentStepIndex === null ? null : `Step ${String(dto.currentStepIndex)}`,
        updatedAt: dto.updatedAt,
        updatedLabel: formatPublishedLabel(dto.updatedAt),
        authorId: dto.author.id,
        authorName: dto.author.nickname,
        authorAvatarUrl: dto.author.avatar?.url ? resolveFileUrl(dto.author.avatar.url) : FALLBACK_AVATAR_URL,
    }
}

export function adaptHomeCommunity(dto: HomeCommunityDTO): HomeCommunityViewModel {
    let toneIndex = typeof dto.id === 'number' ? dto.id : 0
    if (typeof dto.id !== 'number') {
        for (let index = 0; index < dto.id.length; index += 1) {
            toneIndex += dto.id.charCodeAt(index)
        }
    }
    return {
        id: dto.id,
        slug: dto.slug ?? String(dto.id),
        name: dto.name,
        avatarUrl: dto.avatar?.url ? resolveFileUrl(dto.avatar.url) : FALLBACK_COMMUNITY_URL,
        memberCount: dto.memberCount,
        memberLabel: formatMemberLabel(dto.memberCount),
        description: dto.description,
        growthRate: dto.growthRate,
        growthLabel: typeof dto.growthRate === 'number' ? formatGrowthLabel(dto.growthRate) : undefined,
        hotScore: dto.hotScore,
        followed: dto.followed ?? false,
        updatedAt: dto.updatedAt,
        initial: communityInitial(dto.name),
        tone: COMMUNITY_TONES[toneIndex % COMMUNITY_TONES.length] ?? 'primary',
    }
}

export function adaptHomeCommunities(dto: HomeCommunitiesDTO): HomeCommunitiesViewModel {
    return {
        followedCommunities: dto.followedCommunities.map(adaptHomeCommunity),
        trendingCommunities: dto.trendingCommunities.map(adaptHomeCommunity),
    }
}
