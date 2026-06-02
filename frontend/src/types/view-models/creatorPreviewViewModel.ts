import type { CanvasWorkspaceViewModel } from '@/types/canvas'

export type CreatorPreviewWorkspaceViewModel = CanvasWorkspaceViewModel

export interface CreatorPreviewSubmitViewModel {
    tutorialId: string
    blockers: string[]
    submitted: boolean
}
