import { computed, ref, watch } from 'vue'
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
    const transcodeStatus = useTranscodeStatus()
    let activeTutorialId = tutorialId.value

    function resetTransientState(): void {
        uploadSession.reset()
        transcodeStatus.reset()
    }

    watch(tutorialId, (nextTutorialId) => {
        if (nextTutorialId === activeTutorialId) return
        activeTutorialId = nextTutorialId
        detail.value = null
        resetTransientState()
    })

    async function loadDetail(): Promise<void> {
        if (!tutorialId.value) {
            detail.value = null
            resetTransientState()
            error.value = '上传信息加载失败'
            return
        }
        loading.value = true
        error.value = null
        try {
            detail.value = await creatorRepository.getTutorial(tutorialId.value)
        } catch {
            detail.value = null
            error.value = '上传信息加载失败，请稍后重试'
        } finally {
            loading.value = false
        }
    }

    async function uploadFile(purpose: UploadPurpose, file: File): Promise<void> {
        await uploadSession.upload(purpose, file)
        await loadDetail()
    }

    async function startTranscode(videoId: string | number): Promise<void> {
        await transcodeStatus.start(tutorialId.value, videoId)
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
        transcodeLoading: transcodeStatus.loading,
        transcodePolling: transcodeStatus.polling,
        transcodeError: transcodeStatus.error,
        loadDetail,
        uploadFile,
        startTranscode,
        cancel,
        resetTransientState,
    }
}
