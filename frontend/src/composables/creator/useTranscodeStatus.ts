import { onBeforeUnmount, ref } from 'vue'
import { creatorRepository } from '@/api/creator'
import type { TranscodeStatusDTO } from '@/types/creator'

export function useTranscodeStatus(tutorialId: () => string | number) {
    const transcode = ref<TranscodeStatusDTO | null>(null)
    let statusTimer: ReturnType<typeof window.setTimeout> | null = null

    async function start(videoId: string | number): Promise<void> {
        transcode.value = await creatorRepository.startTranscode(tutorialId(), videoId)
        if (statusTimer) {
            window.clearTimeout(statusTimer)
        }
        statusTimer = window.setTimeout(() => {
            void creatorRepository.getTranscodeStatus(tutorialId(), videoId).then((value) => {
                transcode.value = value
            })
        }, 800)
    }

    async function retry(videoId: string | number): Promise<void> {
        transcode.value = await creatorRepository.retryTranscode(tutorialId(), videoId)
    }

    onBeforeUnmount(() => {
        if (statusTimer) {
            window.clearTimeout(statusTimer)
            statusTimer = null
        }
    })

    return { transcode, start, retry }
}
