/**
 * @deprecated
 * Compatibility layer for legacy home API imports.
 * New code should use src/api/*Api.ts facades.
 */
import { getCommunityPageApi } from '@/api/communityApi'
import { getMockContinueLearning, getMockTutorials } from '@/api/mock/mockHomeApi'
import type {
    ContinueLearningDTO,
    HomeCommunitiesDTO,
    HomeCommunityDTO,
    HomeTutorialDTO,
    HomeTutorialQuery,
    PageResponse,
} from '@/types/home'
import type { BackendCommunityDTO } from '@/api/adapters/communityAdapter'

export function getHomeTutorialsMockApi(query: HomeTutorialQuery = {}): Promise<PageResponse<HomeTutorialDTO>> {
    return getMockTutorials(query)
}

export function getContinueLearningMockApi(): Promise<ContinueLearningDTO | null> {
    return getMockContinueLearning()
}

export async function getHomeCommunitiesMockApi(): Promise<HomeCommunitiesDTO> {
    const page = await getCommunityPageApi()
    const items = page.items.map(toHomeCommunity)
    return {
        followedCommunities: items.filter((item) => item.growthRate !== undefined),
        trendingCommunities: items,
    }
}

function toHomeCommunity(dto: BackendCommunityDTO): HomeCommunityDTO {
    return {
        id: dto.id ?? dto.communityId ?? dto.slug,
        name: dto.name,
        avatar: dto.coverUrl ? { resourceId: dto.id ?? dto.communityId ?? dto.slug, url: dto.coverUrl } : null,
        memberCount: dto.followerCount ?? 0,
        description: dto.description ?? '',
        growthRate: dto.followed ? 0.08 : undefined,
        hotScore: dto.followerCount ?? 0,
        updatedAt: dto.updatedAt ?? dto.createdAt,
    }
}
