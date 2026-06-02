import { ref } from 'vue'
import { creatorRepository } from '@/api/creatorRepository'
import type { UploadPurpose } from '@/types/creator'

export function useUploadSession(tutorialId: () => string | number) {
    const progress = ref(0)
    const status = ref<'IDLE' | 'UPLOADING' | 'COMPLETED' | 'FAILED' | 'CANCELLED'>('IDLE')

    async function upload(purpose: UploadPurpose, filename: string): Promise<void> {
        status.value = 'UPLOADING'
        progress.value = 35
        const session = await creatorRepository.createUploadSession({ tutorialId: tutorialId(), purpose, filename })
        progress.value = 82
        await creatorRepository.completeUploadSession(session.uploadSessionId)
        progress.value = 100
        status.value = 'COMPLETED'
    }

    function cancel(): void {
        status.value = 'CANCELLED'
        progress.value = 0
    }

    return { progress, status, upload, cancel }
}
