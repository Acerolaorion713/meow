import { onBeforeUnmount, ref } from 'vue'
import { creatorRepository } from '@/api/creator'
import type { MediaPipelineStatus, TranscodeStatusDTO, VideoStatus } from '@/types/creator'
import { ApiRequestError } from '@/utils/api'

const POLL_INTERVAL_MS = 2500
const ACTIVE_PIPELINE_CODES = new Set([40937])
const ACTIVE_PIPELINE_STATUSES = new Set([409])
const PROCESSING_VIDEO_STATUSES = new Set<VideoStatus>(['PROCESSING'])
const STARTABLE_VIDEO_STATUSES = new Set<VideoStatus>(['CREATED', 'UPLOADED'])
const TERMINAL_VIDEO_STATUSES = new Set<VideoStatus>(['READY', 'FAILED', 'REPLACED', 'DELETED'])
const PROCESSING_PIPELINE_STATUSES = new Set<MediaPipelineStatus>(['CREATED', 'QUEUED', 'RUNNING'])
const TERMINAL_PIPELINE_STATUSES = new Set<MediaPipelineStatus>(['SUCCEEDED', 'FAILED', 'CANCELED'])

function statusOf(value: TranscodeStatusDTO): VideoStatus {
    return value.videoStatus
}

function pipelineStatusOf(value: TranscodeStatusDTO): MediaPipelineStatus | null {
    return value.pipeline?.status ?? value.pipelineStatus ?? null
}

function isProcessing(value: TranscodeStatusDTO): boolean {
    const pipelineStatus = pipelineStatusOf(value)
    return PROCESSING_VIDEO_STATUSES.has(statusOf(value)) || (pipelineStatus != null && PROCESSING_PIPELINE_STATUSES.has(pipelineStatus))
}

function isTerminal(value: TranscodeStatusDTO): boolean {
    const pipelineStatus = pipelineStatusOf(value)
    return TERMINAL_VIDEO_STATUSES.has(statusOf(value)) || (pipelineStatus != null && TERMINAL_PIPELINE_STATUSES.has(pipelineStatus))
}

function isActivePipelineError(error: unknown): boolean {
    if (!(error instanceof ApiRequestError)) return false
    const message = error.message.toLowerCase()
    return (
        ACTIVE_PIPELINE_CODES.has(error.code ?? 0) ||
        ACTIVE_PIPELINE_STATUSES.has(error.status ?? 0) ||
        message.includes('active media pipeline already exists') ||
        message.includes('active media pipeline exists') ||
        message.includes('media pipeline already exists') ||
        message.includes('resource processing') ||
        message.includes('processing')
    )
}

function errorText(value: TranscodeStatusDTO): string | null {
    const pipelineStatus = pipelineStatusOf(value)
    const message = value.errorMessage ?? value.pipeline?.errorMessage ?? null
    if (statusOf(value) === 'FAILED' || pipelineStatus === 'FAILED') {
        return message ? `转码失败：${message}` : '转码失败，请稍后重试'
    }
    if (pipelineStatus === 'CANCELED') {
        return '转码已取消'
    }
    return null
}

export function useTranscodeStatus() {
    const status = ref<TranscodeStatusDTO | null>(null)
    const loading = ref(false)
    const polling = ref(false)
    const error = ref<string | null>(null)
    let pollTimer: ReturnType<typeof window.setInterval> | null = null

    function stopPolling(): void {
        if (pollTimer) {
            window.clearInterval(pollTimer)
            pollTimer = null
        }
        polling.value = false
    }

    function applyStatus(value: TranscodeStatusDTO): TranscodeStatusDTO {
        status.value = value
        error.value = errorText(value)
        if (isTerminal(value)) {
            stopPolling()
        }
        return value
    }

    async function fetchStatus(tutorialId: string | number, videoId: string | number): Promise<TranscodeStatusDTO> {
        const value = await creatorRepository.getTranscodeStatus(tutorialId, videoId)
        return applyStatus(value)
    }

    function startPolling(tutorialId: string | number, videoId: string | number): void {
        stopPolling()
        polling.value = true
        pollTimer = window.setInterval(() => {
            void fetchStatus(tutorialId, videoId).catch((caught: unknown) => {
                error.value = caught instanceof Error ? caught.message : '转码状态刷新失败'
                stopPolling()
            })
        }, POLL_INTERVAL_MS)
    }

    async function start(tutorialId: string | number, videoId: string | number): Promise<void> {
        loading.value = true
        error.value = null
        try {
            const current = await fetchStatus(tutorialId, videoId)
            const currentStatus = statusOf(current)
            if (isProcessing(current)) {
                startPolling(tutorialId, videoId)
                return
            }
            if (currentStatus === 'READY') {
                stopPolling()
                return
            }
            if (currentStatus === 'FAILED') {
                error.value = errorText(current)
                stopPolling()
                return
            }
            if (!STARTABLE_VIDEO_STATUSES.has(currentStatus)) {
                return
            }

            try {
                const started = await creatorRepository.startTranscode(tutorialId, videoId)
                applyStatus(started)
                if (!isTerminal(started)) {
                    startPolling(tutorialId, videoId)
                }
            } catch (caught: unknown) {
                if (!isActivePipelineError(caught)) {
                    throw caught
                }
                await fetchStatus(tutorialId, videoId)
                startPolling(tutorialId, videoId)
            }
        } catch (caught: unknown) {
            error.value = caught instanceof Error ? caught.message : '转码启动失败'
        } finally {
            loading.value = false
        }
    }

    async function retry(tutorialId: string | number, videoId: string | number): Promise<void> {
        loading.value = true
        error.value = null
        try {
            const value = await creatorRepository.retryTranscode(tutorialId, videoId)
            applyStatus(value)
            if (!isTerminal(value)) {
                startPolling(tutorialId, videoId)
            }
        } catch (caught: unknown) {
            error.value = caught instanceof Error ? caught.message : '转码重试失败'
        } finally {
            loading.value = false
        }
    }

    function reset(): void {
        stopPolling()
        status.value = null
        error.value = null
        loading.value = false
    }

    onBeforeUnmount(stopPolling)

    return {
        status,
        transcode: status,
        loading,
        polling,
        error,
        fetchStatus,
        start,
        startPolling,
        stopPolling,
        retry,
        reset,
    }
}
