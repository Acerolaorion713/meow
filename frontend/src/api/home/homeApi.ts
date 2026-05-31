import { homeApi } from '@/api/homeApi'
import type { ContinueLearningDTO, HomeTutorialDTO, HomeTutorialQuery, PageResponse } from '@/types/home'

export function getHomeTutorialsApi(query: HomeTutorialQuery = {}): Promise<PageResponse<HomeTutorialDTO>> {
    return homeApi.getTutorials(query)
}

export function getContinueLearningApi(): Promise<ContinueLearningDTO | null> {
    return homeApi.getContinueLearning()
}
