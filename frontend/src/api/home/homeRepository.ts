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
import type { CommunitySummaryDTO } from '@/types/community'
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
    const page = await getCommunityPageApi({ view: 'HOT', page: 1, size: 8 })
    const items = page.items.map(adaptBackendCommunityToHomeCommunity)
    const communities: HomeCommunitiesDTO = {
        followedCommunities: items.filter((item) => item.growthRate !== undefined).slice(0, 6),
        trendingCommunities: items.slice(0, 8),
    }
    return adaptHomeCommunities(communities)
}

function adaptBackendCommunityToHomeCommunity(dto: CommunitySummaryDTO) {
    return {
        id: dto.id,
        name: dto.name,
        avatar: dto.coverUrl
            ? {
                resourceId: dto.id,
                url: dto.coverUrl,
            }
            : null,
        memberCount: dto.followerCount,
        description: dto.description ?? '',
        growthRate: dto.followed ? 0.08 : undefined,
        hotScore: dto.followerCount,
        updatedAt: dto.updatedAt,
    }
}
