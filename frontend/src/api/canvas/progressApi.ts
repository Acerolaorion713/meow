import { canvasRepository } from './canvasRepositoryApi'
import type { ProgressDTO, UpdateProgressRequest } from '@/types/progress'

export const progressApi = {
    updateProgress(tutorialId: string | number, payload: UpdateProgressRequest): Promise<ProgressDTO | null> {
        return canvasRepository.updateProgress(tutorialId, payload)
    },
}
