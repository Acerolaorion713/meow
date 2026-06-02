import { canvasRepository } from '@/api/repository'
import type { ProgressDTO, UpdateProgressRequest } from '@/types/progress'

export const progressApi = {
    updateProgress(tutorialId: string | number, payload: UpdateProgressRequest): Promise<ProgressDTO> {
        return canvasRepository.updateProgress(tutorialId, payload) as Promise<ProgressDTO>
    },
}
