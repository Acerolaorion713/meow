import type { PageResponse } from '@/types/api'
import type {
    CommunityCategoriesDTO,
    CommunityCategory,
    CommunityDetail,
    CommunitySummary,
    CommunityTone,
} from '@/types/community'

export interface BackendCommunityDTO {
    communityId?: number
    id?: number
    name: string
    slug: string
    description?: string | null
    coverUrl?: string | null
    status?: string
    createdBy?: number
    followerCount?: number
    followed?: boolean
    createdAt?: string
    updatedAt?: string
}

const DEFAULT_RULES = [
    'Be respectful to other members.',
    'Keep discussions focused on the community topic.',
    'Search existing posts before asking duplicate questions.',
]

const TONES: CommunityTone[] = ['blue', 'teal', 'purple', 'amber', 'rose', 'green', 'cyan']

function compactCount(value = 0): string {
    if (value >= 1000000) return `${(value / 1000000).toFixed(1)}M`
    if (value >= 1000) return `${(value / 1000).toFixed(1)}K`
    return String(value)
}

function communityId(dto: BackendCommunityDTO): string {
    return String(dto.communityId ?? dto.id ?? dto.slug)
}

function toneFor(id: string): CommunityTone {
    let sum = 0
    for (let index = 0; index < id.length; index += 1) {
        sum += id.charCodeAt(index)
    }
    const toneIndex = sum % TONES.length
    return TONES[toneIndex] ?? 'blue'
}

export function adaptBackendCommunitySummary(dto: BackendCommunityDTO): CommunitySummary {
    const id = communityId(dto)
    return {
        id,
        name: dto.name,
        description: dto.description ?? '',
        members: compactCount(dto.followerCount ?? 0),
        icon: dto.name.trim().charAt(0).toUpperCase() || 'C',
        tone: toneFor(id),
    }
}

export function adaptBackendCommunityDirectory(page: PageResponse<BackendCommunityDTO>): CommunityCategoriesDTO {
    const communities = page.items.map(adaptBackendCommunitySummary)
    const category: CommunityCategory = {
        id: 'all',
        title: '全部社区',
        icon: 'mdi-view-grid-outline',
        iconColor: 'primary',
        communities,
    }
    return {
        defaults: {
            online: 'Online',
            createdAt: '',
            rules: DEFAULT_RULES,
        },
        categories: [category],
    }
}

export function adaptBackendCommunityDetail(dto: BackendCommunityDTO): CommunityDetail {
    const summary = adaptBackendCommunitySummary(dto)
    return {
        ...summary,
        online: 'Online',
        createdAt: dto.createdAt ? `Created ${dto.createdAt}` : '',
        rules: DEFAULT_RULES,
    }
}

export function adaptMockCommunityDirectory(page: PageResponse<BackendCommunityDTO>): CommunityCategoriesDTO {
    return adaptBackendCommunityDirectory(page)
}
