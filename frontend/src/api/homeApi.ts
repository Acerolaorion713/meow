import { shouldUseRealApi } from '@/api/env'
import { getMockContinueLearning, getMockTutorials } from '@/api/mock/mockHomeApi'
import { getRealContinueLearning, getRealTutorials } from '@/api/real/homeRealApi'
import type { ContinueLearningDTO, HomeTutorialDTO, HomeTutorialQuery } from '@/types/home'
import type { PageResponse } from '@/types/api'

export const homeApi = {
    getTutorials(query?: HomeTutorialQuery): Promise<PageResponse<HomeTutorialDTO>> {
        return shouldUseRealApi('homeFeed') ? getRealTutorials(query) : getMockTutorials(query)
    },
    getContinueLearning(): Promise<ContinueLearningDTO | null> {
        return shouldUseRealApi('continueLearning') ? getRealContinueLearning() : getMockContinueLearning()
    },
}
