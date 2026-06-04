import { requestNullable } from '@/utils/api'
import type { ContinueLearningDTO, HomeTutorialDTO, HomeTutorialQuery } from '@/types/home'
import type { PageResponse } from '@/types/api'

function withDefaults(query: HomeTutorialQuery = {}) {
    return {
        keyword: query.keyword,
        sort: query.sort ?? 'RECOMMENDED',
        page: query.page ?? 1,
        size: query.size ?? 20,
    }
}

export const homeApi = {
    async getTutorials(query: HomeTutorialQuery = {}): Promise<PageResponse<HomeTutorialDTO>> {
        return requestNullable<PageResponse<HomeTutorialDTO>>('/api/tutorials', {
            params: withDefaults(query),
            optionalAuth: true,
        }).then((data) => data ?? { items: [], page: query.page ?? 1, size: query.size ?? 20, total: 0, hasNext: false })
    },
    getContinueLearning(): Promise<ContinueLearningDTO | null> {
        return requestNullable<ContinueLearningDTO>('/api/me/continue-learning')
    },
}
