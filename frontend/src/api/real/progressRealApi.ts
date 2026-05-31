import { request } from '@/utils/api'
import type { ProgressDTO, UpdateProgressRequest } from '@/types/progress'

export function patchRealProgress(
    tutorialId: string | number,
    payload: UpdateProgressRequest,
): Promise<ProgressDTO> {
    return request<ProgressDTO>(`/api/tutorials/${String(tutorialId)}/progress`, {
        method: 'PATCH',
        data: payload,
    })
}
