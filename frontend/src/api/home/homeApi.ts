import { request } from '@/utils/api'
import type { ContinueLearningDTO, HomeTutorialDTO, HomeTutorialQuery, PageResponse } from '@/types/home'

function withDefaults(query: HomeTutorialQuery = {}): Required<Pick<HomeTutorialQuery, 'sort' | 'page' | 'size'>> &
    Pick<HomeTutorialQuery, 'keyword'> {
    return {
        keyword: query.keyword,
        sort: query.sort ?? 'RECOMMENDED',
        page: query.page ?? 1,
        size: query.size ?? 20,
    }
}

export async function getHomeTutorialsApi(
    query: HomeTutorialQuery = {},
): Promise<PageResponse<HomeTutorialDTO>> {
    const params = withDefaults(query)
    return request<PageResponse<HomeTutorialDTO>>('/api/tutorials', {
        params,
    })
}

export async function getContinueLearningApi(): Promise<ContinueLearningDTO | null> {
    const data = await request<ContinueLearningDTO | null>('/api/me/continue-learning')
    if (!data || !('tutorialId' in data)) return null
    return data
}
