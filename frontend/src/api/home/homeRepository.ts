import { adaptContinueLearning, adaptHomeCommunities, adaptHomeTutorialPage } from '@/api/home/homeAdapter'
import { getCommunityPageApi } from '@/api/communityApi'
import { homeApi } from '@/api/homeApi'
import { useAuthStore } from '@/stores/auth'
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
    const authStore = useAuthStore()
    const [hotPage, followedPage] = await Promise.all([
        getCommunityPageApi({ view: 'HOT', page: 1, size: 8 }),
        authStore.isAuthenticated
            ? getCommunityPageApi({ view: 'FOLLOWED', page: 1, size: 8 })
            : Promise.resolve({ items: [], page: 1, size: 8, total: 0, hasNext: false }),
    ])
    const communities: HomeCommunitiesDTO = {
        followedCommunities: followedPage.items.map(adaptBackendCommunityToHomeCommunity),
        trendingCommunities: hotPage.items.map(adaptBackendCommunityToHomeCommunity),
    }
    return adaptHomeCommunities(communities)
}

function adaptBackendCommunityToHomeCommunity(dto: CommunitySummaryDTO) {
    return {
        id: dto.id,
        slug: dto.slug,
        name: dto.name,
        avatar: dto.coverUrl
            ? {
                resourceId: dto.id,
                url: dto.coverUrl,
            }
            : null,
        memberCount: dto.followerCount,
        description: dto.description ?? '',
        growthRate: undefined,
        hotScore: dto.followerCount,
        followed: dto.followed,
        updatedAt: dto.updatedAt,
    }
}
