import { adaptWorkspace, loadWorkspaceSource } from '@/api/adapters/workspaceAdapter'
import type { CanvasWorkspaceViewModel } from '@/types/canvas'
import type { WorkspaceDTO } from '@/types/workspace'

async function fetchWorkspace(tutorialId: string | number): Promise<WorkspaceDTO> {
    const url = `/mock/data/tutorials/workspaces/${encodeURIComponent(String(tutorialId))}.json`
    const response = await fetch(url)
    if (response.ok) return response.json() as Promise<WorkspaceDTO>

    console.warn(`[mockWorkspaceApi] workspace ${String(tutorialId)} not found, fallback to 101`)

    const fallback = await fetch('/mock/data/tutorials/workspaces/101.json')
    if (!fallback.ok) throw new Error(`${url} load failed (${String(response.status)})`)
    return fallback.json() as Promise<WorkspaceDTO>
}

export async function getMockWorkspace(tutorialId: string | number): Promise<CanvasWorkspaceViewModel> {
    const dto = await fetchWorkspace(tutorialId)
    const source = await loadWorkspaceSource(dto.source)
    return adaptWorkspace(dto, source.text)
}
