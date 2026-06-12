import { canvasRepository } from './canvasRepositoryApi'
import type { CanvasNote, CanvasNoteContentType } from '@/types/canvas'

export const notesApi = {
    getMyNote(tutorialId: string | number): Promise<CanvasNote | null> {
        return canvasRepository.getMyNote(tutorialId)
    },
    saveMyNote(
        tutorialId: string | number,
        input: { content: string; contentType: CanvasNoteContentType },
    ): Promise<CanvasNote | null> {
        return canvasRepository.saveMyNote(tutorialId, input)
    },
}
