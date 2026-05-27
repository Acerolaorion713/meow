import type { ProgressDTO, UpdateProgressRequest } from '@/types/progress'

const KEY = 'meow-mock-progress'

export function patchMockProgress(
    tutorialId: string | number,
    payload: UpdateProgressRequest,
): Promise<ProgressDTO> {
    const raw = localStorage.getItem(KEY)
    const map = raw ? (JSON.parse(raw) as Record<string, ProgressDTO>) : {}
    const dto: ProgressDTO = {
        tutorialId,
        lastPositionMs: payload.lastPositionMs,
        progressPercent: payload.progressPercent,
        currentStepIndex: payload.currentStepIndex,
        updatedAt: new Date().toISOString(),
    }
    map[String(tutorialId)] = dto
    localStorage.setItem(KEY, JSON.stringify(map))
    return Promise.resolve(dto)
}
