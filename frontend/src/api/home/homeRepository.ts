/**
 * @deprecated
 * Compatibility layer for legacy page, store, and composable imports.
 * New code should use src/api/*Api.ts facades.
 * This file should not choose mock/real mode or read public/mock directly.
 */
import { adaptContinueLearning, adaptHomeCommunities, adaptHomeTutorialPage } from '@/api/home/homeAdapter'
import { getCommunityPageApi } from '@/api/communityApi'
import { homeApi } from '@/api/homeApi'
import type {
    HomeCommunitiesViewModel,
    HomeCommunitiesDTO,
    ContinueLearningViewModel,
    HomeTutorialQuery,
    HomeTutorialViewModel,
    PageResponse,
} from '@/types/home'
import type { BackendCommunityDTO } from '@/api/adapters/communityAdapter'
export async function getHomeTutorials(
    query?: HomeTutorialQuery,
): Promise<PageResponse<HomeTutorialViewModel>> {
    const page = await homeApi.getTutorials(query)
    return adaptHomeTutorialPage(page)
}

export async function getContinueLearning(): Promise<ContinueLearningViewModel | null> {
    const item = await homeApi.getContinueLearning()
    return adaptContinueLearning(item)
}

export async function getHomeCommunities(): Promise<HomeCommunitiesViewModel> {
    const page = await getCommunityPageApi()
    const items = page.items.map(adaptBackendCommunityToHomeCommunity)
    const communities: HomeCommunitiesDTO = {
        followedCommunities: items.filter((item) => item.growthRate !== undefined).slice(0, 6),
        trendingCommunities: items.slice(0, 8),
    }
    return adaptHomeCommunities(communities)
}

function adaptBackendCommunityToHomeCommunity(dto: BackendCommunityDTO) {
    return {
        id: dto.id ?? dto.communityId ?? dto.slug,
        name: dto.name,
        avatar: dto.coverUrl
            ? {
                resourceId: dto.id ?? dto.communityId ?? dto.slug,
                url: dto.coverUrl,
            }
            : null,
        memberCount: dto.followerCount ?? 0,
        description: dto.description ?? '',
        growthRate: dto.followed ? 0.08 : undefined,
        hotScore: dto.followerCount ?? 0,
        updatedAt: dto.updatedAt ?? dto.createdAt,
    }
}
