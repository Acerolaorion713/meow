import { canvasRepository } from '@/api/repository'
import type { CanvasWorkspaceViewModel } from '@/types/canvas'

export const workspaceApi = {
    getWorkspace(tutorialId: string | number): Promise<CanvasWorkspaceViewModel> {
        return canvasRepository.getWorkspace(tutorialId)
    },
}
