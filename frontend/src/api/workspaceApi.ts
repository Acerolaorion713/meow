import { shouldUseRealApi } from '@/api/env'
import { getMockWorkspace } from '@/api/mock/mockWorkspaceApi'
import { getRealWorkspace } from '@/api/real/workspaceRealApi'
import type { CanvasWorkspaceViewModel } from '@/types/canvas'

export const workspaceApi = {
    getWorkspace(tutorialId: string | number): Promise<CanvasWorkspaceViewModel> {
        return shouldUseRealApi('workspace') ? getRealWorkspace(tutorialId) : getMockWorkspace(tutorialId)
    },
}
