import { patchRealProgress } from '@/api/real/progressRealApi'
import type { ProgressDTO, UpdateProgressRequest } from '@/types/progress'

export const progressApi = {
    updateProgress(tutorialId: string | number, payload: UpdateProgressRequest): Promise<ProgressDTO> {
        return patchRealProgress(tutorialId, payload)
    },
}
