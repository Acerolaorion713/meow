/**
 * @deprecated
 * Compatibility layer for legacy page, store, and composable imports.
 * New code should use src/api/*Api.ts facades.
 * This file should not choose mock/real mode or read public/mock directly.
 */
import { homeApi } from '@/api/homeApi'
import type { ContinueLearningDTO, HomeTutorialDTO, HomeTutorialQuery, PageResponse } from '@/types/home'

export function getHomeTutorialsApi(query: HomeTutorialQuery = {}): Promise<PageResponse<HomeTutorialDTO>> {
    return homeApi.getTutorials(query)
}

export function getContinueLearningApi(): Promise<ContinueLearningDTO | null> {
    return homeApi.getContinueLearning()
}
