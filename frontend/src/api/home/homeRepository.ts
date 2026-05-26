import { adaptContinueLearning, adaptHomeCommunities, adaptHomeTutorialPage } from '@/api/home/homeAdapter'
import { getContinueLearningApi, getHomeTutorialsApi } from '@/api/home/homeApi'
import {
    getContinueLearningMockApi,
    getHomeCommunitiesMockApi,
    getHomeTutorialsMockApi,
} from '@/api/home/homeMockApi'
import type {
    HomeCommunitiesViewModel,
    ContinueLearningViewModel,
    HomeTutorialQuery,
    HomeTutorialViewModel,
    PageResponse,
} from '@/types/home'
import { isMockEnabled } from '@/utils/env'

const useMock = isMockEnabled()

export async function getHomeTutorials(
    query?: HomeTutorialQuery,
): Promise<PageResponse<HomeTutorialViewModel>> {
    const page = useMock ? await getHomeTutorialsMockApi(query) : await getHomeTutorialsApi(query)
    return adaptHomeTutorialPage(page)
}

export async function getContinueLearning(): Promise<ContinueLearningViewModel | null> {
    const item = useMock ? await getContinueLearningMockApi() : await getContinueLearningApi()
    return adaptContinueLearning(item)
}

export async function getHomeCommunities(): Promise<HomeCommunitiesViewModel> {
    // Home community real API is pending API contract.
    // API DOCs currently places communities under future/post-stage APIs,
    // so we keep using home mock data as a temporary sidebar data source.
    const communities = await getHomeCommunitiesMockApi()
    return adaptHomeCommunities(communities)
}
