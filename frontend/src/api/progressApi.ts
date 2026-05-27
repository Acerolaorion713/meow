import { shouldUseRealApi } from '@/api/env'
import { patchMockProgress } from '@/api/mock/mockProgressApi'
import { patchRealProgress } from '@/api/real/progressRealApi'
import type { ProgressDTO, UpdateProgressRequest } from '@/types/progress'

export const progressApi = {
    updateProgress(tutorialId: string | number, payload: UpdateProgressRequest): Promise<ProgressDTO> {
        return shouldUseRealApi('progress') ? patchRealProgress(tutorialId, payload) : patchMockProgress(tutorialId, payload)
    },
}
