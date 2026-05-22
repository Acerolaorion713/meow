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

const FALLBACK_COVER_URL = '/mock/home/assets/placeholders/cover.png'
const FALLBACK_AVATAR_URL = '/mock/home/assets/placeholders/avatar.png'
const FALLBACK_COMMUNITY_URL = '/mock/home/assets/placeholders/community.png'
const COMMUNITY_TONES = ['primary', 'secondary', 'info', 'warning', 'amber']

function formatDuration(durationMs: number): string {
    const totalSeconds = Math.max(0, Math.floor(durationMs / 1000))
    const hours = Math.floor(totalSeconds / 3600)
    const minutes = Math.floor((totalSeconds % 3600) / 60)
    const seconds = totalSeconds % 60

    if (hours > 0) {
        return `${String(hours)}:${String(minutes).padStart(2, '0')}:${String(seconds).padStart(2, '0')}`
    }

    return `${String(minutes)}:${String(seconds).padStart(2, '0')}`
}

function formatCompactNumber(value: number): string {
    if (value >= 1_000_000) {
        return `${Number.parseFloat((value / 1_000_000).toFixed(1))}M`
    }
    if (value >= 1_000) {
        return `${Number.parseFloat((value / 1_000).toFixed(1))}K`
    }
    return String(value)
}

function formatViewLabel(value: number): string {
    return `${formatCompactNumber(value)} views`
}

function formatMemberLabel(value: number): string {
    return `${formatCompactNumber(value)} members`
}

function formatGrowthLabel(value: number): string {
    const percent = Math.round(value * 100)
    return `${percent >= 0 ? '+' : ''}${String(percent)}% this week`
}

function communityInitial(name: string): string {
    return (name.trim().charAt(0) || 'C').toUpperCase()
}

function formatPublishedLabel(value: string): string {
    const publishedAt = new Date(value)
    const now = new Date()
    const diffMs = now.getTime() - publishedAt.getTime()
    if (Number.isNaN(publishedAt.getTime()) || diffMs < 0) {
        return value
    }

    const minute = 60 * 1000
    const hour = 60 * minute
    const day = 24 * hour
    const month = 30 * day
    const year = 365 * day

    if (diffMs < hour) {
        const minutes = Math.max(1, Math.floor(diffMs / minute))
        return `${minutes} ${minutes === 1 ? 'minute' : 'minutes'} ago`
    }
    if (diffMs < day) {
        const hours = Math.floor(diffMs / hour)
        return `${hours} ${hours === 1 ? 'hour' : 'hours'} ago`
    }
    if (diffMs < month) {
        const days = Math.floor(diffMs / day)
        return `${days} ${days === 1 ? 'day' : 'days'} ago`
    }
    if (diffMs < year) {
        const months = Math.floor(diffMs / month)
        return `${months} ${months === 1 ? 'month' : 'months'} ago`
    }

    const years = Math.floor(diffMs / year)
    return `${years} ${years === 1 ? 'year' : 'years'} ago`
}

function inferCategory(dto: HomeTutorialDTO): string {
    const text = `${dto.title} ${dto.summary}`.toLowerCase()
    if (text.includes('figma') || text.includes('design') || text.includes('ui/ux')) return 'Design'
    if (text.includes('bake') || text.includes('cake') || text.includes('kitchen')) return 'Baking'
    if (text.includes('wood')) return 'Woodworking'
    if (text.includes('music') || text.includes('theory') || text.includes('chord')) return 'Music'
    if (text.includes('react') || text.includes('node') || text.includes('typescript') || text.includes('code')) {
        return 'Programming'
    }
    return 'Tutorials'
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
        currentStepLabel: dto.currentStepIndex === null ? null : `Step ${String(dto.currentStepIndex)}`,
        updatedAt: dto.updatedAt,
        updatedLabel: formatPublishedLabel(dto.updatedAt),
        authorId: dto.author.id,
        authorName: dto.author.nickname,
        authorAvatarUrl: dto.author.avatar?.url ?? FALLBACK_AVATAR_URL,
    }
}

export function adaptHomeCommunity(dto: HomeCommunityDTO): HomeCommunityViewModel {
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
        tone: COMMUNITY_TONES[dto.id % COMMUNITY_TONES.length] ?? 'primary',
    }
}

export function adaptHomeCommunities(dto: HomeCommunitiesDTO): HomeCommunitiesViewModel {
    return {
        followedCommunities: dto.followedCommunities.map(adaptHomeCommunity),
        trendingCommunities: dto.trendingCommunities.map(adaptHomeCommunity),
    }
}
