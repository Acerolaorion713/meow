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

const FALLBACK_COVER_URL = '/mock/home/assets/placeholders/cover.png'
const FALLBACK_AVATAR_URL = '/mock/home/assets/placeholders/avatar.png'
const FALLBACK_COMMUNITY_URL = '/mock/home/assets/placeholders/community.png'
const COMMUNITY_TONES = ['primary', 'secondary', 'info', 'warning', 'amber']

function communityInitial(name: string): string {
    return (name.trim().charAt(0) || 'C').toUpperCase()
}

function inferCategory(dto: HomeTutorialDTO): string {
    const text = `${dto.title} ${dto.summary}`.toLowerCase()
    if (text.includes('figma') || text.includes('design') || text.includes('ui/ux') || text.includes('设计')) return '设计'
    if (text.includes('bake') || text.includes('cake') || text.includes('kitchen') || text.includes('烘焙')) return '烘焙'
    if (text.includes('wood') || text.includes('木工')) return '木工'
    if (text.includes('music') || text.includes('theory') || text.includes('chord') || text.includes('乐理')) return '音乐'
    if (text.includes('react') || text.includes('node') || text.includes('typescript') || text.includes('code')) {
        return '编程'
    }
    return '教程'
}

export function adaptHomeTutorial(dto: HomeTutorialDTO): HomeTutorialViewModel {
    const thumbnailUrl = dto.cover?.url ?? FALLBACK_COVER_URL
    const durationLabel = formatDuration(dto.durationMs)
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
        authorAvatarUrl: dto.author.avatar?.url ?? FALLBACK_AVATAR_URL,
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
        channelAvatar: dto.author.avatar?.url ?? FALLBACK_AVATAR_URL,
        views: viewLabel,
        likes: formatCompactNumber(dto.stats.likeCount),
        comments: formatCompactNumber(dto.stats.commentCount),
    }
}

export function adaptHomeTutorialPage(
    page: PageResponse<HomeTutorialDTO>,
): PageResponse<HomeTutorialViewModel> {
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
        thumbnailUrl: dto.cover?.url ?? FALLBACK_COVER_URL,
        durationMs: dto.durationMs,
        durationLabel: formatDuration(dto.durationMs),
        lastPositionMs: dto.lastPositionMs,
        lastPositionLabel: formatDuration(dto.lastPositionMs),
        progressPercent: dto.progressPercent,
        progressValue: Math.round(Math.min(Math.max(dto.progressPercent, 0), 1) * 100),
        currentStepIndex: dto.currentStepIndex,
        currentStepLabel: dto.currentStepIndex === null ? null : `第 ${String(dto.currentStepIndex)} 步`,
        updatedAt: dto.updatedAt,
        updatedLabel: formatPublishedLabel(dto.updatedAt),
        authorId: dto.author.id,
        authorName: dto.author.nickname,
        authorAvatarUrl: dto.author.avatar?.url ?? FALLBACK_AVATAR_URL,
    }
}

export function adaptHomeCommunity(dto: HomeCommunityDTO): HomeCommunityViewModel {
    const toneIndex = typeof dto.id === 'number' ? dto.id : Math.abs([...String(dto.id)].reduce((sum, char) => sum + char.charCodeAt(0), 0))
    return {
        id: dto.id,
        name: dto.name,
        avatarUrl: dto.avatar?.url ?? FALLBACK_COMMUNITY_URL,
        memberCount: dto.memberCount,
        memberLabel: formatMemberLabel(dto.memberCount),
        description: dto.description,
        growthRate: dto.growthRate,
        growthLabel: typeof dto.growthRate === 'number' ? formatGrowthLabel(dto.growthRate) : undefined,
        hotScore: dto.hotScore,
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
