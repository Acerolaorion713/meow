import type { PageResponse } from '@/types/api'
import type { HomeTutorialViewModel } from '@/types/home'

export type SearchType = 'ALL' | 'TUTORIAL' | 'USER' | 'COMMUNITY'
export type SearchSort = 'RELEVANCE' | 'LATEST' | 'HOT'
export type SearchResultType = 'TUTORIAL' | 'USER' | 'COMMUNITY'
export type MatchedField = 'TITLE' | 'SUMMARY' | 'NICKNAME' | 'USERNAME' | 'COMMUNITY_NAME' | 'COMMUNITY_DESCRIPTION'

export interface SearchQuery {
    q: string
    type: SearchType
    sort: SearchSort
    page: number
    size: number
}

export interface SearchResponseDTO {
    keyword: string
    type: SearchType
    sort: SearchSort
    items: SearchResultItemDTO[]
    page: number
    size: number
    total: number
    hasNext: boolean
}

export interface SearchResultItemDTO {
    id: string
    type: SearchResultType
    score: number
    matchedFields: MatchedField[]
    tutorial?: TutorialSearchDTO
    user?: UserSearchDTO
    community?: CommunitySearchDTO
}

export interface TutorialSearchDTO {
    id: number | string
    title: string
    summary: string
    cover: { resourceId: number | string; url: string } | null
    durationMs: number
    publishedAt: string
    author: {
        id: number | string
        nickname: string
        avatarUrl: string | null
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

export interface UserSearchDTO {
    id: number | string
    nickname: string
    username: string
    avatarUrl: string | null
    level: string
    stats: {
        publishedTutorialCount: number
        followerCount: number
    }
    viewerState: {
        followed: boolean
        self: boolean
    } | null
}

export interface CommunitySearchDTO {
    id: number | string
    name: string
    slug: string
    description: string
    avatarUrl: string | null
    stats: {
        tutorialCount: number
        followerCount: number
    }
    followed: boolean
}

export interface SearchViewModel {
    tutorials: HomeTutorialViewModel[]
    users: UserSearchDTO[]
    communities: CommunitySearchDTO[]
    raw: SearchResultItemDTO[]
}
