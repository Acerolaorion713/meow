import { request } from '@/utils/api'
import { adaptWorkspace, loadWorkspaceSource } from '@/api/adapters/workspaceAdapter'
import type { CanvasWorkspaceViewModel } from '@/types/canvas'
import type { WorkspaceDTO } from '@/types/workspace'

export async function getRealWorkspace(tutorialId: string | number): Promise<CanvasWorkspaceViewModel> {
    const dto = await request<WorkspaceDTO>(`/api/tutorials/${String(tutorialId)}/workspace`, {
        optionalAuth: true,
    })
    const source = await loadWorkspaceSource(dto.source)
    return adaptWorkspace(dto, source.text)
}
