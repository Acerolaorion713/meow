export interface UpdateProgressRequest {
    lastPositionMs: number
    progressPercent: number
    currentStepIndex: number | null
}

export interface ProgressDTO extends UpdateProgressRequest {
    tutorialId: number | string
    updatedAt: string
}
