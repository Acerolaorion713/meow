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
    const loading = ref(false)
    const error = ref<string | null>(null)
    const primaryVideoId = computed(() => detail.value?.primaryVideo?.id ?? null)
    const uploadSession = useUploadSession(() => tutorialId.value, () => primaryVideoId.value)
    const transcodeStatus = useTranscodeStatus(() => tutorialId.value)

    async function loadDetail(): Promise<void> {
        if (!tutorialId.value) {
            detail.value = null
            error.value = '上传信息加载失败'
            return
        }
        loading.value = true
        error.value = null
        try {
            detail.value = await creatorRepository.getTutorial(tutorialId.value)
        } catch (caught) {
            detail.value = null
            error.value = caught instanceof Error ? caught.message : '上传信息加载失败'
        } finally {
            loading.value = false
        }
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
        loading,
        error,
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
