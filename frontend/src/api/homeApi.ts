import { getRealContinueLearning, getRealTutorials } from '@/api/real/homeRealApi'
import type { ContinueLearningDTO, HomeTutorialDTO, HomeTutorialQuery } from '@/types/home'
import type { PageResponse } from '@/types/api'

export const homeApi = {
    getTutorials(query?: HomeTutorialQuery): Promise<PageResponse<HomeTutorialDTO>> {
        return getRealTutorials(query)
    },
    getContinueLearning(): Promise<ContinueLearningDTO | null> {
        return getRealContinueLearning()
    },
}
