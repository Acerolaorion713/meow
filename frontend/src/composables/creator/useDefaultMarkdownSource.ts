import { creatorRepository } from '@/api/creator'
import type { AuthoringTutorialDetailDTO } from '@/types/creator'
import { createDefaultCreatorMarkdownSource } from '@/utils/creatorMarkdownMeta'

const pendingByTutorialId = new Map<string, Promise<AuthoringTutorialDetailDTO>>()

export async function ensureDefaultMarkdownSource(
    tutorialId: string | number,
    currentDetail?: AuthoringTutorialDetailDTO | null,
): Promise<AuthoringTutorialDetailDTO> {
    const id = String(tutorialId)
    const initialDetail = currentDetail ?? await creatorRepository.getTutorial(id)
    if (initialDetail.sourceUrl) return initialDetail

    const pending = pendingByTutorialId.get(id)
    if (pending) return pending

    const task = (async () => {
        const latest = await creatorRepository.getTutorial(id)
        if (latest.sourceUrl) return latest

        const defaultSource = createDefaultCreatorMarkdownSource(latest.title)
        await creatorRepository.saveSource(id, defaultSource)
        return creatorRepository.getTutorial(id)
    })()

    pendingByTutorialId.set(id, task)
    try {
        return await task
    } finally {
        pendingByTutorialId.delete(id)
    }
}
