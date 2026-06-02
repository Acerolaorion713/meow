import { mockDelay } from '@/api/mock/mockDelay'
import { mockStore } from '@/api/mock/mockStore'
import type { PageResponse } from '@/types/api'
import type { ContinueLearningDTO, HomeTutorialDTO, HomeTutorialQuery } from '@/types/home'

export const homeMockRepository = {
    getTutorials(query?: HomeTutorialQuery): Promise<PageResponse<HomeTutorialDTO>> {
        return mockDelay(mockStore.getHomeTutorials(query))
    },
    getContinueLearning(): Promise<ContinueLearningDTO | null> {
        return mockDelay(mockStore.getContinueLearning())
    },
}
