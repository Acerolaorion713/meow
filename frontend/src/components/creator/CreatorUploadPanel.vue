<script setup lang="ts">
import { computed } from 'vue'
import type { CreatorUploadCardViewModel, TranscodeStatusDTO, UploadPurpose } from '@/types/creator'

type VideoUploadState = 'EMPTY' | 'UPLOADING' | 'UPLOADED' | 'PROCESSING' | 'READY' | 'FAILED' | 'CANCELED'
type SlotUploadState = NonNullable<CreatorUploadCardViewModel['state']>

const props = defineProps<{
    progress: number
    status: 'IDLE' | 'UPLOADING' | 'COMPLETED' | 'CANCELLED' | 'FAILED'
    disabled?: boolean
    uploadError?: string | null
    videoFileName?: string | null
    transcode: TranscodeStatusDTO | null
    transcodeLoading?: boolean
    transcodePolling?: boolean
    transcodeError?: string | null
    uploadCards: CreatorUploadCardViewModel[]
}>()

defineEmits<{
    uploadVideo: []
    uploadAsset: [purpose: UploadPurpose]
    cancel: []
}>()

const pipelineStatus = computed(() => props.transcode?.pipeline?.status ?? props.transcode?.pipelineStatus ?? null)
const transcodeStatus = computed(() => props.transcode?.videoStatus ?? props.transcode?.status ?? null)
const isTranscoding = computed(() => props.transcodeLoading || props.transcodePolling || transcodeStatus.value === 'PROCESSING' || ['CREATED', 'QUEUED', 'RUNNING'].includes(pipelineStatus.value ?? ''))
const videoState = computed<VideoUploadState>(() => {
    if (props.status === 'UPLOADING') return 'UPLOADING'
    if (props.status === 'FAILED') return 'FAILED'
    if (props.status === 'CANCELLED') return 'CANCELED'
    if (transcodeStatus.value === 'READY' || pipelineStatus.value === 'SUCCEEDED') return 'READY'
    if (isTranscoding.value) return 'PROCESSING'
    if (props.status === 'COMPLETED' || transcodeStatus.value === 'UPLOADED' || transcodeStatus.value === 'CREATED') return 'UPLOADED'
    return 'EMPTY'
})
const canCancelVideo = computed(() => ['UPLOADING', 'UPLOADED', 'READY', 'FAILED', 'CANCELED'].includes(videoState.value))
const transcodeMessage = computed(() => {
    if (!props.transcode) return props.transcodeError ?? ''
    const failureMessage = props.transcode.pipeline?.errorMessage ?? props.transcode.errorMessage ?? props.transcodeError
    if (transcodeStatus.value === 'READY' || pipelineStatus.value === 'SUCCEEDED') return '转码完成'
    if (transcodeStatus.value === 'FAILED' || pipelineStatus.value === 'FAILED') return `转码失败：${failureMessage ?? '请稍后重试'}`
    if (pipelineStatus.value === 'CANCELED') return '转码已取消'
    if (transcodeStatus.value === 'PROCESSING' && pipelineStatus.value === 'RUNNING') return '视频转码中'
    if (transcodeStatus.value === 'PROCESSING' && ['CREATED', 'QUEUED'].includes(pipelineStatus.value ?? '')) return '转码任务排队中'
    if (transcodeStatus.value === 'PROCESSING') return '视频转码中'
    if (transcodeStatus.value === 'CREATED' || transcodeStatus.value === 'UPLOADED') return '等待转码'
    return props.transcodeError ?? '转码状态刷新中'
})
const transcodeAlertType = computed(() => {
    if (transcodeStatus.value === 'READY' || pipelineStatus.value === 'SUCCEEDED') return 'success'
    if (transcodeStatus.value === 'FAILED' || pipelineStatus.value === 'FAILED' || pipelineStatus.value === 'CANCELED') return 'warning'
    return 'info'
})

function slotIcon(state: SlotUploadState | undefined): string {
    if (state === 'UPLOADING') return 'mdi-loading'
    if (state === 'FAILED') return 'mdi-alert-circle-outline'
    if (state === 'READY') return 'mdi-check-circle-outline'
    if (state === 'CANCELED') return 'mdi-close-circle-outline'
    return 'mdi-alert-circle-outline'
}

function slotClass(state: SlotUploadState | undefined): string {
    if (state === 'UPLOADING') return 'creator-mini-upload--uploading'
    if (state === 'FAILED') return 'creator-mini-upload--failed'
    if (state === 'READY') return 'creator-mini-upload--ready'
    if (state === 'CANCELED') return 'creator-mini-upload--canceled'
    return 'creator-mini-upload--empty'
}
</script>

<template>
    <v-card class="creator-flow-card" variant="flat">
        <h2>素材上传</h2>
        <label>视频文件 <span>*</span></label>
        <button class="creator-video-drop" type="button" :disabled="disabled" @click="$emit('uploadVideo')">
            <v-btn
                v-if="canCancelVideo && videoState !== 'PROCESSING'"
                class="creator-upload-cancel-icon"
                icon="mdi-close"
                variant="text"
                density="compact"
                color="error"
                aria-label="取消视频上传"
                @click.stop="$emit('cancel')"
            />
            <v-icon :icon="videoState === 'READY' ? 'mdi-check-circle-outline' : videoState === 'FAILED' ? 'mdi-alert-circle-outline' : 'mdi-video-outline'" size="34" />
            <strong>{{ videoState === 'EMPTY' ? '点击或拖拽上传视频' : `视频状态：${videoState}` }}</strong>
            <small>{{ disabled ? '正在加载教程上传信息...' : videoFileName ?? '支持 mp4 / mov / webm，上传后会转码' }}</small>
            <v-progress-linear v-if="status === 'UPLOADING'" :model-value="progress" height="6" rounded />
            <v-progress-linear v-else-if="videoState === 'PROCESSING'" indeterminate height="6" rounded />
        </button>

        <div class="creator-upload-mini-grid">
            <button
                v-for="item in uploadCards"
                :key="item.purpose"
                :class="['creator-mini-upload', slotClass(item.state)]"
                type="button"
                :disabled="disabled"
                @click="$emit('uploadAsset', item.purpose)"
            >
                <v-btn
                    v-if="item.state === 'READY' || item.state === 'FAILED' || item.state === 'CANCELED'"
                    class="creator-upload-cancel-icon"
                    icon="mdi-close"
                    variant="text"
                    density="compact"
                    aria-label="重新选择素材"
                    @click.stop="$emit('uploadAsset', item.purpose)"
                />
                <v-icon :icon="slotIcon(item.state)" size="24" :class="{ 'mdi-spin': item.state === 'UPLOADING' }" />
                <strong>{{ item.title }}</strong>
                <span v-if="!item.required">（可选）</span>
                <small>{{ item.hint }}</small>
            </button>
        </div>

        <v-alert v-if="transcode || transcodeError" class="mt-4" :type="transcodeAlertType" variant="tonal" density="compact">
            <div class="d-flex flex-column ga-2">
                <span>{{ transcodeMessage }}</span>
                <v-progress-linear v-if="isTranscoding" indeterminate height="6" rounded />
            </div>
        </v-alert>
        <v-alert v-if="uploadError" class="mt-4" type="warning" variant="tonal" density="compact">
            当前素材暂时无法上传，请稍后再试。
        </v-alert>
    </v-card>
</template>
