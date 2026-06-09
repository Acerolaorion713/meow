import type { ApiResponse, PageResponse } from '@/types/api'

export type { ApiResponse, PageResponse }

export type HomeTutorialSort = 'RECOMMENDED' | 'LATEST' | 'HOT'

export interface HomeResourceRefDTO {
    resourceId: number | string
    url: string
}

export interface HomeTutorialDTO {
    id: number | string
    title: string
    summary: string
    cover: HomeResourceRefDTO | null
    coverUrl?: string | null
    posterUrl?: string | null
    primaryVideo?: {
        posterUrl?: string | null
    } | null
    durationMs: number | null
    publishedAt: string
    author: {
        id: number | string
        nickname: string
        avatar: HomeResourceRefDTO | null
    }
    stats: {
        viewCount: number
        likeCount: number
        commentCount: number
        saveCount: number
    }
    viewerState?: {
        liked: boolean
        saved: boolean
    } | null
}

export interface ContinueLearningDTO {
    tutorialId: number | string
    title: string
    summary: string
    cover: HomeResourceRefDTO | null
    posterUrl?: string | null
    primaryVideo?: {
        posterUrl?: string | null
    } | null
    author: {
        id: number | string
        nickname: string
        avatar: HomeResourceRefDTO | null
    }
    durationMs: number | null
    lastPositionMs: number
    progressPercent: number
    currentStepIndex: number | null
    updatedAt: string
}

export interface HomeCommunityDTO {
    id: number | string
    slug?: string
    name: string
    avatar: HomeResourceRefDTO | null
    memberCount: number
    description?: string
    growthRate?: number
    hotScore?: number
    followed?: boolean
    updatedAt?: string
}

export interface HomeCommunitiesDTO {
    followedCommunities: HomeCommunityDTO[]
    trendingCommunities: HomeCommunityDTO[]
}

export interface HomeTutorialQuery {
    keyword?: string
    sort?: HomeTutorialSort
    page?: number
    size?: number
}

export interface HomeTutorialViewModel {
    id: number | string
    title: string
    summary: string
    thumbnailUrl: string
    durationMs: number | null
    durationLabel: string
    publishedAt: string
    publishedLabel: string
    authorId: number | string
    authorName: string
    authorAvatarUrl: string | null
    viewCount: number
    likeCount: number
    commentCount: number
    saveCount: number
    viewLabel: string
    liked: boolean
    saved: boolean
    category?: string
    thumbnail: string
    duration: string
    channel: string
    channelAvatar: string
    views: string
    likes: string
    comments: string
}

export interface ContinueLearningViewModel {
    tutorialId: number | string
    title: string
    summary: string
    thumbnailUrl: string
    durationMs: number | null
    durationLabel: string
    lastPositionMs: number
    lastPositionLabel: string
    progressPercent: number
    progressValue: number
    currentStepIndex: number | null
    currentStepLabel: string | null
    updatedAt: string
    updatedLabel: string
    authorId: number | string
    authorName: string
    authorAvatarUrl: string | null
}

export interface HomeCommunityViewModel {
    id: number | string
    slug: string
    name: string
    avatarUrl: string | null
    memberCount: number
    memberLabel: string
    description?: string
    growthRate?: number
    growthLabel?: string
    hotScore?: number
    followed: boolean
    updatedAt?: string
    initial: string
    tone: string
}

export interface HomeCommunitiesViewModel {
    followedCommunities: HomeCommunityViewModel[]
    trendingCommunities: HomeCommunityViewModel[]
}
