import { computed, ref } from 'vue'
import { useRoute } from 'vue-router'
import { useTranscodeStatus } from '@/composables/creator/useTranscodeStatus'
import { useUploadSession } from '@/composables/creator/useUploadSession'
import type { UploadPurpose } from '@/types/creator'

export function useCreatorUpload() {
    const route = useRoute()
    const tutorialId = computed(() => String(route.params.tutorialId ?? '101'))
    const uploadSession = useUploadSession(() => tutorialId.value)
    const transcodeStatus = useTranscodeStatus(() => tutorialId.value)

    async function simulateUpload(purpose: UploadPurpose, filename: string): Promise<void> {
        await uploadSession.upload(purpose, filename)
    }

    async function startTranscode(videoId: string | number): Promise<void> {
        await transcodeStatus.start(videoId)
    }

    function cancel(): void {
        uploadSession.cancel()
    }

    return { tutorialId, progress: uploadSession.progress, status: uploadSession.status, transcode: transcodeStatus.transcode, simulateUpload, startTranscode, cancel }
}
