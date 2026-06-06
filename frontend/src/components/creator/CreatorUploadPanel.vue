<script setup lang="ts">
import type { TranscodeStatusDTO, UploadPurpose } from '@/types/creator'

defineProps<{
    progress: number
    status: 'IDLE' | 'UPLOADING' | 'COMPLETED' | 'CANCELLED' | 'FAILED'
    disabled?: boolean
    uploadError?: string | null
    videoFileName?: string | null
    transcode: TranscodeStatusDTO | null
    uploadCards: { title: string; purpose: UploadPurpose; required: boolean; icon: string; hint: string }[]
}>()

defineEmits<{
    uploadVideo: []
    uploadAsset: [purpose: UploadPurpose]
    cancel: []
}>()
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

        <v-alert v-if="transcode" class="mt-4" :type="transcode.status === 'READY' ? 'success' : 'info'" variant="tonal" density="compact">
            {{ transcode.pipeline?.message }} · {{ transcode.pipeline?.progress }}%
        </v-alert>
        <v-alert v-if="uploadError" class="mt-4" type="warning" variant="tonal" density="compact">
            当前素材暂时无法上传，请稍后再试。
        </v-alert>
        <v-btn v-if="status === 'UPLOADING'" class="mt-2" variant="text" color="error" @click="$emit('cancel')">取消上传</v-btn>
    </v-card>
</template>
