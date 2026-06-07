import { adaptHomeTutorialPage } from '@/api/home'
import { formatCompactNumber } from '@/utils/format'
import type { PageResponse } from '@/types/api'
import type {
    CommunityCardViewModel,
    CommunityOverviewDTO,
    CommunityOverviewViewModel,
    CommunitySidebarViewModel,
    CommunitySummaryDTO,
    CommunityTone,
    CommunityTutorialDTO,
} from '@/types/community'
import type { HomeTutorialDTO, HomeTutorialViewModel } from '@/types/home'
import { resolveFileUrl } from '@/utils/fileUrl'

const TONES: CommunityTone[] = [
    'blue',
    'teal',
    'purple',
    'amber',
    'rose',
    'green',
    'cyan',
    'indigo',
    'orange',
]

function toneFor(value: string): CommunityTone {
    let sum = 0
    for (let index = 0; index < value.length; index += 1) {
        sum += value.charCodeAt(index)
    }
    return TONES[sum % TONES.length] ?? 'blue'
}

function formatYearMonth(value: string): string {
    const date = new Date(value)
    if (Number.isNaN(date.getTime())) return '未知'
    return `${String(date.getFullYear())}.${String(date.getMonth() + 1).padStart(2, '0')}`
}

function normalizeCommunityTutorial(dto: CommunityTutorialDTO): HomeTutorialDTO {
    return {
        ...dto,
        summary: dto.summary ?? '',
        durationMs: dto.durationMs ?? 0,
        publishedAt: dto.publishedAt ?? '',
        cover: dto.cover
            ? {
                resourceId: dto.cover.resourceId ?? dto.id,
                url: dto.cover.url,
            }
            : null,
    }
}

export function adaptCommunityOverview(dto: CommunityOverviewDTO): CommunityOverviewViewModel {
    return {
        communityCount: dto.communityCount,
        tutorialCount: dto.tutorialCount,
        followCount: dto.followCount,
    }
}

export function adaptCommunityCard(dto: CommunitySummaryDTO): CommunityCardViewModel {
    const id = String(dto.id)
    const name = dto.name.trim()
    const rawDescription = dto.description?.trim()
    let description = rawDescription ?? '暂无简介'
    if (!description) description = '暂无简介'

    return {
        id,
        numericId: dto.id,
        slug: dto.slug,
        name,
        description,
        iconText: name ? name.charAt(0).toUpperCase() : 'C',
        iconUrl: resolveFileUrl(dto.coverUrl),
        tone: toneFor(dto.slug),
        followerCount: dto.followerCount,
        tutorialCount: dto.tutorialCount,
        followerLabel: `${formatCompactNumber(dto.followerCount)} 关注`,
        tutorialLabel: `${formatCompactNumber(dto.tutorialCount)} 教程`,
        href: `/community/${dto.slug}`,
        followed: dto.followed,
        createdAt: dto.createdAt,
        updatedAt: dto.updatedAt,
        latestTutorialPublishedAt: dto.latestTutorialPublishedAt,
    }
}

export function adaptCommunityPage(
    page: PageResponse<CommunitySummaryDTO>,
): PageResponse<CommunityCardViewModel> {
    return {
        ...page,
        items: page.items.map(adaptCommunityCard),
    }
}

export function adaptCommunitySidebar(dto: CommunitySummaryDTO): CommunitySidebarViewModel {
    const card = adaptCommunityCard(dto)

    return {
        id: dto.id,
        slug: card.slug,
        name: card.name,
        description: card.description,
        iconText: card.iconText,
        iconUrl: card.iconUrl,
        tone: card.tone,
        followerLabel: card.followerLabel,
        tutorialLabel: card.tutorialLabel,
        createdLabel: `创建于 ${formatYearMonth(dto.createdAt)}`,
        followed: card.followed,
        followerCount: card.followerCount,
        tutorialCount: card.tutorialCount,
    }
}

export function adaptCommunityTutorial(dto: CommunityTutorialDTO): HomeTutorialViewModel {
    const tutorial = adaptHomeTutorialPage({
        items: [normalizeCommunityTutorial(dto)],
        page: 1,
        size: 1,
        total: 1,
        hasNext: false,
    }).items[0]

    if (!tutorial) {
        throw new Error('Failed to adapt community tutorial')
    }

    return tutorial
}

export function adaptCommunityTutorialPage(
    page: PageResponse<CommunityTutorialDTO>,
): PageResponse<HomeTutorialViewModel> {
    return adaptHomeTutorialPage({
        ...page,
        items: page.items.map(normalizeCommunityTutorial),
    })
}
