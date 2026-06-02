import { computed, ref } from 'vue'
import { useRoute } from 'vue-router'
import { creatorRepository } from '@/api/creatorRepository'
import type { TranscodeStatusDTO, UploadPurpose } from '@/types/creator'

export function useCreatorUpload() {
    const route = useRoute()
    const tutorialId = computed(() => String(route.params.tutorialId ?? '101'))
    const progress = ref(0)
    const status = ref<'IDLE' | 'UPLOADING' | 'COMPLETED' | 'FAILED' | 'CANCELLED'>('IDLE')
    const transcode = ref<TranscodeStatusDTO | null>(null)

    async function simulateUpload(purpose: UploadPurpose, filename: string): Promise<void> {
        status.value = 'UPLOADING'
        progress.value = 35
        const session = await creatorRepository.createUploadSession({ tutorialId: tutorialId.value, purpose, filename })
        progress.value = 82
        await creatorRepository.completeUploadSession(session.uploadSessionId)
        progress.value = 100
        status.value = 'COMPLETED'
    }

    async function startTranscode(videoId: string | number): Promise<void> {
        transcode.value = await creatorRepository.startTranscode(tutorialId.value, videoId)
        window.setTimeout(() => {
            void creatorRepository.getTranscodeStatus(tutorialId.value, videoId).then((value) => {
                transcode.value = value
            })
        }, 800)
    }

    function cancel(): void {
        status.value = 'CANCELLED'
        progress.value = 0
    }

    return { tutorialId, progress, status, transcode, simulateUpload, startTranscode, cancel }
}
