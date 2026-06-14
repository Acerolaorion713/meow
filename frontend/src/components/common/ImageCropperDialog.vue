<script setup lang="ts">
import { useImageCropperDialog } from '@/composables/common/useImageCropperDialog'
import type {
    CropPurpose,
    ImageCropperConfirmPayload,
    ImageCropperOutputMimeType,
} from '@/types/imageCropper'

const props = withDefaults(
    defineProps<{
        modelValue: boolean
        file?: File | null
        imageUrl?: string | null
        purpose: CropPurpose
        aspectRatio: number
        outputWidth: number
        outputHeight: number
        circularPreview?: boolean
        title?: string
        confirmText?: string
        outputMimeType?: ImageCropperOutputMimeType
        quality?: number
    }>(),
    {
        file: null,
        imageUrl: null,
        circularPreview: false,
        title: undefined,
        confirmText: '使用裁剪图片',
        outputMimeType: 'image/jpeg',
        quality: 0.9,
    },
)

const emit = defineEmits<{
    'update:modelValue': [value: boolean]
    confirm: [payload: ImageCropperConfirmPayload]
    cancel: []
}>()

const {
    cropViewport,
    imageElement,
    mainCanvas,
    sourceUrl,
    imageReady,
    loading,
    cropError,
    qualityWarning,
    scaleMultiplier,
    dialogTitle,
    isAvatarCrop,
    frameStyle,
    canConfirm,
    resetCrop,
    startDrag,
    moveDrag,
    endDrag,
    handleWheel,
    handleImageLoad,
    handleImageError,
    confirmCrop,
    cancel,
} = useImageCropperDialog(props, emit)
</script>

<template>
    <v-dialog
        :model-value="modelValue"
        width="min(860px, calc(100vw - 32px))"
        @update:model-value="(value) => { if (!value) cancel(); else emit('update:modelValue', value) }"
    >
        <v-card class="image-cropper-dialog" variant="flat">
            <div class="image-cropper-dialog__header">
                <div>
                    <h3>{{ dialogTitle }}</h3>
                    <p>拖动图片调整位置，使用滚轮或滑块缩放。</p>
                </div>
                <v-btn icon="mdi-close" variant="text" @click="cancel" />
            </div>

            <div class="image-cropper-dialog__body" :class="{ 'image-cropper-dialog__body--avatar': isAvatarCrop }">
                <div
                    ref="cropViewport"
                    class="image-cropper-dialog__viewport"
                    :class="{ 'image-cropper-dialog__viewport--avatar': isAvatarCrop }"
                    :style="frameStyle"
                    @pointerdown.prevent="startDrag"
                    @pointermove.prevent="moveDrag"
                    @pointerup="endDrag"
                    @pointercancel="endDrag"
                    @pointerleave="endDrag"
                    @wheel.prevent="handleWheel"
                >
                        <canvas
                            v-show="imageReady"
                            ref="mainCanvas"
                            class="image-cropper-dialog__main-canvas"
                        />
                </div>
                <img
                    v-if="sourceUrl"
                    ref="imageElement"
                    :src="sourceUrl"
                    alt=""
                    draggable="false"
                    aria-hidden="true"
                    class="image-cropper-dialog__source-image"
                    @load="handleImageLoad"
                    @error="handleImageError"
                >
            </div>

            <div class="image-cropper-dialog__controls">
                <v-icon icon="mdi-magnify-minus-outline" />
                <v-slider v-model="scaleMultiplier" :min="1" :max="5" :step="0.01" hide-details color="primary" />
                <v-icon icon="mdi-magnify-plus-outline" />
                <v-btn variant="outlined" prepend-icon="mdi-restore" @click="resetCrop">重置</v-btn>
            </div>

            <v-alert v-if="qualityWarning" type="warning" variant="tonal" density="compact">{{ qualityWarning }}</v-alert>
            <v-alert v-if="cropError" type="error" variant="tonal" density="compact">{{ cropError }}</v-alert>

            <div class="image-cropper-dialog__actions">
                <v-btn variant="text" :disabled="loading" @click="cancel">取消</v-btn>
                <v-btn color="primary" variant="flat" :loading="loading" :disabled="!canConfirm" @click="confirmCrop">
                    {{ confirmText }}
                </v-btn>
            </div>
        </v-card>
    </v-dialog>
</template>
