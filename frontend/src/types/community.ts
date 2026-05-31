import type { HomeTutorialDTO } from '@/types/home'

export type CommunityStatus = 'ACTIVE' | 'ARCHIVED' | 'DELETED'
export type CommunityListView = 'ALL' | 'HOT' | 'LATEST' | 'FOLLOWED'

export type CommunityTone =
    | 'blue'
    | 'yellow'
    | 'purple'
    | 'pink'
    | 'orange'
    | 'teal'
    | 'green'
    | 'red'
    | 'gray'
    | 'rose'
    | 'indigo'
    | 'amber'
    | 'slate'
    | 'violet'
    | 'emerald'
    | 'cyan'
    | 'stone'

export interface CommunityOverviewDTO {
    communityCount: number
    tutorialCount: number
    followCount: number
}

export interface CommunitySummaryDTO {
    id: number
    slug: string
    name: string
    description: string | null
    coverUrl: string | null
    status: 'ACTIVE'
    followerCount: number
    tutorialCount: number
    followed: boolean
    createdAt: string
    updatedAt: string
    latestTutorialPublishedAt: string | null
}

export type CommunityDetailDTO = CommunitySummaryDTO

export interface CreateCommunityRequest {
    name: string
    slug: string
    description?: string | null
}

export type CreateCommunityResponseDTO = CommunityDetailDTO

export interface CommunityFollowStateDTO {
    communityId: number
    followed: boolean
    followerCount: number
}

export interface CommunityTutorialDTO
    extends Omit<HomeTutorialDTO, 'summary' | 'cover' | 'durationMs' | 'publishedAt'> {
    summary: string | null
    cover: {
        resourceId: number | null
        url: string
    } | null
    durationMs: number | null
    publishedAt: string | null
    community: {
        id: number
        slug: string
        name: string
    }
}

export interface CommunityOverviewViewModel {
    communityCount: number
    tutorialCount: number
    followCount: number
}

export interface CommunityCardViewModel {
    id: string
    numericId: number
    slug: string
    name: string
    description: string
    iconText: string
    iconUrl: string | null
    tone: CommunityTone
    followerCount: number
    tutorialCount: number
    followerLabel: string
    tutorialLabel: string
    href: string
    followed: boolean
    createdAt: string
    updatedAt: string
    latestTutorialPublishedAt: string | null
}

export interface CommunitySidebarViewModel {
    id: number
    slug: string
    name: string
    description: string
    iconText: string
    iconUrl: string | null
    tone: CommunityTone
    followerLabel: string
    tutorialLabel: string
    createdLabel: string
    followed: boolean
    followerCount: number
    tutorialCount: number
}
