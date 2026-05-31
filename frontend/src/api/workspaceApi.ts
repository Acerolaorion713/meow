import { getRealWorkspace } from '@/api/real/workspaceRealApi'
import type { CanvasWorkspaceViewModel } from '@/types/canvas'

export const workspaceApi = {
    getWorkspace(tutorialId: string | number): Promise<CanvasWorkspaceViewModel> {
        return getRealWorkspace(tutorialId)
    },
}
