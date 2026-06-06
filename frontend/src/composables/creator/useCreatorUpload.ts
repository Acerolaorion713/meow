import { computed, ref } from 'vue'
import { useRoute } from 'vue-router'
import { creatorRepository } from '@/api/creator'
import { useTranscodeStatus } from '@/composables/creator'
import { useUploadSession } from '@/composables/creator'
import type { AuthoringTutorialDetailDTO } from '@/types/creator'
import type { UploadPurpose } from '@/types/creator'

export function useCreatorUpload() {
    const route = useRoute()
    const tutorialId = computed(() => String(route.params.tutorialId ?? ''))
    const detail = ref<AuthoringTutorialDetailDTO | null>(null)
    const primaryVideoId = computed(() => detail.value?.primaryVideo?.id ?? null)
    const uploadSession = useUploadSession(() => tutorialId.value, () => primaryVideoId.value)
    const transcodeStatus = useTranscodeStatus(() => tutorialId.value)

    async function loadDetail(): Promise<void> {
        if (!tutorialId.value) {
            detail.value = null
            return
        }
        detail.value = await creatorRepository.getTutorial(tutorialId.value)
    }

    async function uploadFile(purpose: UploadPurpose, file: File): Promise<void> {
        await uploadSession.upload(purpose, file)
        await loadDetail()
    }

    async function startTranscode(videoId: string | number): Promise<void> {
        await transcodeStatus.start(videoId)
    }

    function cancel(): void {
        uploadSession.cancel()
    }

    return {
        tutorialId,
        detail,
        primaryVideoId,
        progress: uploadSession.progress,
        status: uploadSession.status,
        uploadError: uploadSession.error,
        transcode: transcodeStatus.transcode,
        loadDetail,
        uploadFile,
        startTranscode,
        cancel,
    }
}
