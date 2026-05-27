import { adaptContinueLearning, adaptHomeCommunities, adaptHomeTutorialPage } from '@/api/home/homeAdapter'
import { homeApi } from '@/api/homeApi'
import {
    getHomeCommunitiesMockApi,
} from '@/api/home/homeMockApi'
import type {
    HomeCommunitiesViewModel,
    ContinueLearningViewModel,
    HomeTutorialQuery,
    HomeTutorialViewModel,
    PageResponse,
} from '@/types/home'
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
    // Home community real API is pending API contract.
    // API DOCs currently places communities under future/post-stage APIs,
    // so we keep using home mock data as a temporary sidebar data source.
    const communities = await getHomeCommunitiesMockApi()
    return adaptHomeCommunities(communities)
}
