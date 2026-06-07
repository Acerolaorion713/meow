<script setup lang="ts">
import { computed } from 'vue'
import type { TranscodeStatusDTO, UploadPurpose } from '@/types/creator'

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
    uploadCards: { title: string; purpose: UploadPurpose; required: boolean; icon: string; hint: string }[]
}>()

defineEmits<{
    uploadVideo: []
    uploadAsset: [purpose: UploadPurpose]
    cancel: []
}>()

const pipelineStatus = computed(() => props.transcode?.pipeline?.status ?? props.transcode?.pipelineStatus ?? null)
const transcodeStatus = computed(() => props.transcode?.videoStatus ?? props.transcode?.status ?? null)
const isTranscoding = computed(() => props.transcodeLoading || props.transcodePolling || transcodeStatus.value === 'PROCESSING' || ['CREATED', 'QUEUED', 'RUNNING'].includes(pipelineStatus.value ?? ''))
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
</script>

<template>
    <v-card class="creator-flow-card" variant="flat">
        <h2>素材上传</h2>
        <label>视频文件 <span>*</span></label>
        <button class="creator-video-drop" type="button" :disabled="disabled" @click="$emit('uploadVideo')">
            <v-icon icon="mdi-video-outline" size="34" />
            <strong>{{ status === 'COMPLETED' ? `视频已上传（${videoFileName ?? '已完成'}）` : '点击或拖拽上传视频' }}</strong>
            <small>{{ disabled ? '正在加载教程上传信息...' : '支持 mp4 / mov / webm，上传后会转码' }}</small>
            <v-progress-linear v-if="status === 'UPLOADING'" :model-value="progress" height="6" rounded />
        </button>
        <v-btn
            v-if="status === 'COMPLETED'"
            class="creator-video-cancel-btn"
            variant="outlined"
            color="error"
            prepend-icon="mdi-close-circle-outline"
            @click="$emit('cancel')"
        >
            取消视频上传
        </v-btn>

        <div class="creator-upload-mini-grid">
            <button
                v-for="item in uploadCards"
                :key="item.purpose"
                class="creator-mini-upload"
                type="button"
                :disabled="disabled"
                @click="$emit('uploadAsset', item.purpose)"
            >
                <v-icon :icon="item.icon" size="26" />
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
        <v-btn v-if="status === 'UPLOADING'" class="mt-2" variant="text" color="error" @click="$emit('cancel')">取消上传</v-btn>
    </v-card>
</template>
