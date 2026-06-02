import { ref } from 'vue'
import { creatorRepository } from '@/api/creatorRepository'
import type { TranscodeStatusDTO } from '@/types/creator'

export function useTranscodeStatus(tutorialId: () => string | number) {
    const transcode = ref<TranscodeStatusDTO | null>(null)

    async function start(videoId: string | number): Promise<void> {
        transcode.value = await creatorRepository.startTranscode(tutorialId(), videoId)
        window.setTimeout(() => {
            void creatorRepository.getTranscodeStatus(tutorialId(), videoId).then((value) => {
                transcode.value = value
            })
        }, 800)
    }

    async function retry(videoId: string | number): Promise<void> {
        transcode.value = await creatorRepository.retryTranscode(tutorialId(), videoId)
    }

    return { transcode, start, retry }
}
