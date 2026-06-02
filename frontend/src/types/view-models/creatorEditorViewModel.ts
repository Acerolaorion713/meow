export interface CreatorEditorStepViewModel {
    index: number
    title: string
    startTimeMs: number | null
    endTimeMs: number | null
}

export type CreatorEditorModeViewModel = 'source' | 'split' | 'preview'
