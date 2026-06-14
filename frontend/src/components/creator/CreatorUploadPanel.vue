<script setup lang="ts">
import { computed } from 'vue'
import type { CreatorUploadCardViewModel, TranscodeStatusDTO, UploadPurpose, VideoStatus } from '@/types/creator'

type VideoUploadState = 'EMPTY' | 'UPLOADING' | 'UPLOADED' | 'PROCESSING' | 'READY' | 'FAILED' | 'CANCELED'
type SlotUploadState = NonNullable<CreatorUploadCardViewModel['state']>

const props = defineProps<{
    progress: number
    status: 'IDLE' | 'UPLOADING' | 'COMPLETED' | 'CANCELLED' | 'FAILED'
    disabled?: boolean
    uploadError?: string | null
    videoFileName?: string | null
    videoCleared?: boolean
    primaryVideoStatus?: VideoStatus
    primaryVideoSourceUrl?: string | null
    primaryVideoPlaybackUrl?: string | null
    videoPreviewUrl?: string | null
    transcode: TranscodeStatusDTO | null
    transcodeLoading?: boolean
    transcodePolling?: boolean
    transcodeError?: string | null
    uploadCards: CreatorUploadCardViewModel[]
}>()

const emit = defineEmits<{
    uploadVideo: []
    uploadVideoFile: [file: File]
    uploadAsset: [purpose: UploadPurpose]
    uploadAssetFile: [purpose: UploadPurpose, file: File]
    removeVideo: []
    removeAsset: [purpose: UploadPurpose]
}>()

const pipelineStatus = computed(() => props.transcode?.pipeline?.status ?? props.transcode?.pipelineStatus ?? null)
const transcodeStatus = computed(() => props.transcode?.videoStatus ?? props.transcode?.status ?? null)
const effectiveVideoStatus = computed(() => transcodeStatus.value ?? props.primaryVideoStatus ?? 'EMPTY')

function resolveVideoUploadUiState(input: {
    localStatus: typeof props.status
    videoStatus?: VideoStatus | null
    pipelineStatus?: string | null
    sourceUrl?: string | null
    playbackUrl?: string | null
    posterUrl?: string | null
    hasCurrentTranscode: boolean
    videoCleared?: boolean
}): VideoUploadState {
    if (input.videoCleared) return 'EMPTY'
    if (input.localStatus === 'UPLOADING') return 'UPLOADING'
    if (input.localStatus === 'FAILED') return 'FAILED'
    if (input.localStatus === 'CANCELLED') return 'CANCELED'

    if (input.hasCurrentTranscode && ['CREATED', 'QUEUED', 'RUNNING'].includes(input.pipelineStatus ?? '')) return 'PROCESSING'
    if (input.hasCurrentTranscode && input.pipelineStatus === 'SUCCEEDED') return (input.playbackUrl ?? input.posterUrl) ? 'READY' : 'FAILED'
    if (input.hasCurrentTranscode && (input.pipelineStatus === 'FAILED' || input.pipelineStatus === 'CANCELED')) return 'FAILED'

    const status = input.videoStatus
    if (!status || status === 'EMPTY' || status === 'CREATED' || status === 'REPLACED' || status === 'DELETED') return 'EMPTY'
    if (status === 'UPLOADED') return input.sourceUrl || input.localStatus === 'COMPLETED' ? 'UPLOADED' : 'EMPTY'
    if (status === 'PROCESSING') return 'PROCESSING'
    if (status === 'READY') return (input.playbackUrl ?? input.posterUrl) ? 'READY' : 'FAILED'

    return 'FAILED'
}

const videoState = computed<VideoUploadState>(() => {
    return resolveVideoUploadUiState({
        localStatus: props.status,
        videoStatus: effectiveVideoStatus.value,
        pipelineStatus: pipelineStatus.value,
        sourceUrl: props.primaryVideoSourceUrl,
        playbackUrl: props.transcode?.playbackUrl ?? props.primaryVideoPlaybackUrl,
        posterUrl: props.transcode?.posterUrl ?? props.videoPreviewUrl,
        hasCurrentTranscode: props.transcode !== null,
        videoCleared: props.videoCleared,
    })
})

const canUploadVideo = computed(() => !props.disabled && ['EMPTY', 'FAILED', 'CANCELED'].includes(videoState.value))
const canRemoveVideo = computed(() => ['UPLOADED', 'READY', 'FAILED', 'CANCELED'].includes(videoState.value))
const coverCard = computed(() => props.uploadCards.find((item) => item.purpose === 'COVER') ?? null)
const helperCards = computed(() => props.uploadCards.filter((item) => item.purpose === 'SOURCE_MARKDOWN' || item.purpose === 'SUBTITLE'))

const videoStatusLabel = computed(() => {
    if (videoState.value === 'UPLOADING') return '上传中'
    if (videoState.value === 'UPLOADED') return '已上传'
    if (videoState.value === 'PROCESSING') return '转码中'
    if (videoState.value === 'READY') return '转码完成'
    if (videoState.value === 'FAILED') return '转码失败'
    if (videoState.value === 'CANCELED') return '失败'
    return '未上传'
})

const videoMessage = computed(() => {
    const failureMessage = props.transcode?.pipeline?.errorMessage ?? props.transcode?.errorMessage ?? props.transcodeError ?? props.uploadError
    if (videoState.value === 'UPLOADING') return '视频上传中'
    if (videoState.value === 'UPLOADED') return '等待转码 / 生成预览'
    if (videoState.value === 'PROCESSING') return '正在转码 / 正在生成预览'
    if (videoState.value === 'READY') return '视频已就绪'
    if (videoState.value === 'FAILED') return failureMessage ?? '请移除后重新上传'
    return '支持 mp4 / mov / webm，上传后会转码'
})

function slotStatusLabel(state: SlotUploadState | undefined): string {
    if (state === 'UPLOADING') return '上传中'
    if (state === 'FAILED') return '失败'
    if (state === 'READY') return '已上传'
    if (state === 'CANCELED') return '失败'
    return '未上传'
}

function slotIcon(state: SlotUploadState | undefined): string {
    if (state === 'UPLOADING') return 'mdi-loading'
    if (state === 'FAILED') return 'mdi-alert-circle-outline'
    if (state === 'READY') return 'mdi-check-circle-outline'
    if (state === 'CANCELED') return 'mdi-close-circle-outline'
    return 'mdi-tray-arrow-up'
}

function slotClass(state: SlotUploadState | undefined): string {
    if (state === 'UPLOADING') return 'creator-asset-card--uploading'
    if (state === 'FAILED' || state === 'CANCELED') return 'creator-asset-card--failed'
    if (state === 'READY') return 'creator-asset-card--ready'
    return 'creator-asset-card--empty'
}

function canUploadSlot(item: CreatorUploadCardViewModel): boolean {
    return !props.disabled && (item.state === 'EMPTY' || item.state === 'FAILED' || item.state === 'CANCELED' || !item.state)
}

function canRemoveSlot(item: CreatorUploadCardViewModel): boolean {
    return item.state === 'READY' || item.state === 'FAILED' || item.state === 'CANCELED'
}

function requestUploadVideo(): void {
    if (!canUploadVideo.value) return
    emit('uploadVideo')
}

function requestUploadAsset(item: CreatorUploadCardViewModel | null): void {
    if (!item || !canUploadSlot(item)) return
    emit('uploadAsset', item.purpose)
}

function handleVideoDrop(event: DragEvent): void {
    if (!canUploadVideo.value) return
    const file = event.dataTransfer?.files[0]
    if (!file) return
    emit('uploadVideoFile', file)
}

function handleAssetDrop(item: CreatorUploadCardViewModel | null, event: DragEvent): void {
    if (!item || !canUploadSlot(item)) return
    const file = event.dataTransfer?.files[0]
    if (!file) return
    emit('uploadAssetFile', item.purpose, file)
}
</script>

<template>
    <v-card class="creator-flow-card creator-upload-panel" variant="flat">
        <h2>素材上传</h2>

        <div class="creator-upload-panel__scroll">
            <div class="creator-upload-section-head">
                <label>视频文件 <span>*</span></label>
                <v-chip class="creator-upload-status-chip" :class="`creator-upload-status-chip--${videoState.toLowerCase()}`" size="small" variant="tonal">
                    {{ videoStatusLabel }}
                </v-chip>
            </div>
            <button
                class="creator-video-drop creator-asset-card"
                :class="[`creator-asset-card--${videoState.toLowerCase()}`, { 'creator-asset-card--locked': !canUploadVideo }]"
                type="button"
                :disabled="disabled || videoState === 'UPLOADING' || videoState === 'PROCESSING'"
                @click="requestUploadVideo"
                @dragover.prevent
                @drop.prevent="handleVideoDrop"
            >
                <v-btn
                    v-if="canRemoveVideo"
                    class="creator-upload-cancel-icon"
                    icon="mdi-close"
                    variant="text"
                    density="compact"
                    color="error"
                    aria-label="移除当前视频"
                    @click.stop="emit('removeVideo')"
                />
                <v-img v-if="videoPreviewUrl && videoState !== 'EMPTY' && videoState !== 'FAILED' && videoState !== 'CANCELED'" class="creator-asset-media" :src="videoPreviewUrl" cover />
                <div v-else class="creator-asset-empty">
                    <v-icon :icon="videoState === 'FAILED' ? 'mdi-alert-circle-outline' : 'mdi-video-plus-outline'" size="38" />
                    <strong>{{ videoState === 'FAILED' ? '视频上传失败' : '点击或拖拽上传视频' }}</strong>
                    <small>{{ videoMessage }}</small>
                    <v-progress-linear v-if="status === 'UPLOADING'" :model-value="progress" height="6" rounded />
                </div>
                <div v-if="videoState === 'UPLOADED' || videoState === 'PROCESSING'" class="creator-asset-overlay">
                    <v-progress-circular indeterminate size="28" width="3" />
                    <strong>{{ videoStatusLabel }}</strong>
                    <small>{{ videoMessage }}</small>
                </div>
                <div v-else-if="videoState === 'READY' || videoState === 'FAILED'" class="creator-asset-state-pill" :class="`creator-asset-state-pill--${videoState.toLowerCase()}`">
                    <v-icon :icon="videoState === 'READY' ? 'mdi-check-circle-outline' : 'mdi-alert-circle-outline'" size="16" />
                    {{ videoStatusLabel }}
                </div>
            </button>

            <div class="creator-upload-section-head">
                <label>封面图</label>
                <v-chip class="creator-upload-status-chip" :class="`creator-upload-status-chip--${(coverCard?.state ?? 'EMPTY').toLowerCase()}`" size="small" variant="tonal">
                    {{ slotStatusLabel(coverCard?.state) }}
                </v-chip>
            </div>
            <button
                v-if="coverCard"
                class="creator-cover-drop creator-asset-card"
                :class="[slotClass(coverCard.state), { 'creator-asset-card--locked': !canUploadSlot(coverCard) }]"
                type="button"
                :disabled="disabled || coverCard.state === 'UPLOADING'"
                @click="requestUploadAsset(coverCard)"
                @dragover.prevent
                @drop.prevent="handleAssetDrop(coverCard, $event)"
            >
                <v-btn
                    v-if="canRemoveSlot(coverCard)"
                    class="creator-upload-cancel-icon"
                    icon="mdi-close"
                    variant="text"
                    density="compact"
                    color="error"
                    aria-label="移除当前自定义封面"
                    @click.stop="emit('removeAsset', coverCard.purpose)"
                />
                <v-img v-if="coverCard.state === 'READY' && coverCard.previewUrl" class="creator-asset-media" :src="coverCard.previewUrl" cover />
                <div v-else class="creator-asset-empty">
                    <v-icon :icon="slotIcon(coverCard.state)" size="34" :class="{ 'mdi-spin': coverCard.state === 'UPLOADING' }" />
                    <strong>{{ coverCard.state === 'READY' ? '自定义封面已上传' : '未上传自定义封面' }}</strong>
                    <small>{{ coverCard.state === 'READY' ? coverCard.fileName ?? '自定义封面' : '发布后默认使用视频首帧' }}</small>
                    <span v-if="coverCard.state !== 'READY'" class="creator-asset-action-text">点击上传封面</span>
                </div>
            </button>

            <label>辅助文件</label>
            <div class="creator-upload-mini-grid">
                <button
                    v-for="item in helperCards"
                    :key="item.purpose"
                    :class="['creator-mini-upload', 'creator-asset-card', slotClass(item.state), { 'creator-asset-card--locked': !canUploadSlot(item) }]"
                    type="button"
                    :disabled="disabled || item.state === 'UPLOADING'"
                    @click="requestUploadAsset(item)"
                    @dragover.prevent
                    @drop.prevent="handleAssetDrop(item, $event)"
                >
                    <v-btn
                        v-if="canRemoveSlot(item)"
                        class="creator-upload-cancel-icon"
                        icon="mdi-close"
                        variant="text"
                        density="compact"
                        aria-label="移除素材"
                        @click.stop="emit('removeAsset', item.purpose)"
                    />
                    <div class="creator-mini-upload__main">
                        <v-icon :icon="slotIcon(item.state)" size="20" :class="{ 'mdi-spin': item.state === 'UPLOADING' }" />
                        <div>
                            <strong>{{ item.title }}</strong>
                            <small v-if="item.state === 'READY'">{{ item.fileName ?? '已上传文件' }}</small>
                            <small v-else>{{ item.hint }}</small>
                        </div>
                    </div>
                    <v-chip class="creator-mini-upload__status" size="x-small" variant="tonal">{{ slotStatusLabel(item.state) }}</v-chip>
                </button>
            </div>
        </div>
    </v-card>
</template>
