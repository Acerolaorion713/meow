import { homeRepository } from '@/api/repository'
import type { ContinueLearningDTO, HomeTutorialDTO, HomeTutorialQuery } from '@/types/home'
import type { PageResponse } from '@/types/api'

export const homeApi = {
    getTutorials(query?: HomeTutorialQuery): Promise<PageResponse<HomeTutorialDTO>> {
        return homeRepository.getTutorials(query)
    },
    getContinueLearning(): Promise<ContinueLearningDTO | null> {
        return homeRepository.getContinueLearning()
    },
}
