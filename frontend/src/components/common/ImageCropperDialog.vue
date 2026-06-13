<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'

export type CropPurpose = 'avatar' | 'profile-background' | 'community-cover' | 'tutorial-cover'

export interface ImageCropperConfirmPayload {
    blob: Blob
    file: File
    previewUrl: string
    width: number
    height: number
}

interface Rect {
    x: number
    y: number
    width: number
    height: number
}

const allowedTypes = new Set(['image/png', 'image/jpeg', 'image/webp'])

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
        outputMimeType?: 'image/png' | 'image/jpeg' | 'image/webp'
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

const cropViewport = ref<HTMLElement | null>(null)
const imageElement = ref<HTMLImageElement | null>(null)
const previewCanvas = ref<HTMLCanvasElement | null>(null)
const objectUrl = ref<string | null>(null)
const sourceUrl = ref<string | null>(null)
const imageReady = ref(false)
const loading = ref(false)
const cropError = ref<string | null>(null)
const qualityWarning = ref<string | null>(null)
const naturalSize = ref({ width: 0, height: 0 })
const frameSize = ref({ width: 0, height: 0 })
const scaleMultiplier = ref(1)
const offset = ref({ x: 0, y: 0 })
const dragging = ref(false)
const dragStart = ref({ x: 0, y: 0, offsetX: 0, offsetY: 0 })

const dialogTitle = computed(() => props.title ?? (props.purpose === 'avatar' ? '调整头像' : '调整图片'))
const previewLabel = computed(() => (props.purpose === 'profile-background' ? '4:1 背景预览' : '最终预览'))
const frameStyle = computed(() => ({ aspectRatio: String(props.aspectRatio) }))
const actualScale = computed(() => getMinScale() * scaleMultiplier.value)
const displaySize = computed(() => ({
    width: naturalSize.value.width * actualScale.value,
    height: naturalSize.value.height * actualScale.value,
}))
const imageStyle = computed(() => ({
    width: `${String(displaySize.value.width)}px`,
    height: `${String(displaySize.value.height)}px`,
    left: `calc(50% + ${String(offset.value.x)}px)`,
    top: `calc(50% + ${String(offset.value.y)}px)`,
}))
const canConfirm = computed(() => imageReady.value && !loading.value && !cropError.value)

function releaseObjectUrl(): void {
    if (objectUrl.value) URL.revokeObjectURL(objectUrl.value)
    objectUrl.value = null
}

function resetState(): void {
    scaleMultiplier.value = 1
    offset.value = { x: 0, y: 0 }
    naturalSize.value = { width: 0, height: 0 }
    frameSize.value = { width: 0, height: 0 }
    imageReady.value = false
    loading.value = false
    cropError.value = null
    qualityWarning.value = null
}

function getMinScale(): number {
    const frame = frameSize.value
    const natural = naturalSize.value
    if (!frame.width || !frame.height || !natural.width || !natural.height) return 1
    return Math.max(frame.width / natural.width, frame.height / natural.height)
}

function clampScale(): void {
    scaleMultiplier.value = Math.min(5, Math.max(1, scaleMultiplier.value))
}

function clampOffset(): void {
    const frame = frameSize.value
    const display = displaySize.value
    if (!frame.width || !frame.height || !display.width || !display.height) return
    const limitX = Math.max(0, (display.width - frame.width) / 2)
    const limitY = Math.max(0, (display.height - frame.height) / 2)
    offset.value = {
        x: Math.min(limitX, Math.max(-limitX, offset.value.x)),
        y: Math.min(limitY, Math.max(-limitY, offset.value.y)),
    }
}

function clampTransform(): void {
    clampScale()
    clampOffset()
}

function resetCrop(): void {
    scaleMultiplier.value = 1
    offset.value = { x: 0, y: 0 }
    clampTransform()
    drawPreviewCanvas()
}

function syncFrameSize(): void {
    const rect = cropViewport.value?.getBoundingClientRect()
    if (!rect) return
    frameSize.value = { width: rect.width, height: rect.height }
    clampTransform()
    drawPreviewCanvas()
}

function validateFile(file: File | null | undefined): boolean {
    if (!file) return true
    if (!allowedTypes.has(file.type)) {
        cropError.value = '仅支持 PNG、JPG、WebP 图片'
        return false
    }
    return true
}

function handleImageLoad(): void {
    const image = imageElement.value
    if (!image) return
    naturalSize.value = { width: image.naturalWidth, height: image.naturalHeight }
    qualityWarning.value =
        image.naturalWidth < props.outputWidth || image.naturalHeight < props.outputHeight
            ? '图片分辨率较低，裁剪后可能略模糊'
            : null
    void nextTick(() => {
        syncFrameSize()
        resetCrop()
        imageReady.value = true
        drawPreviewCanvas()
    })
}

function handleImageError(): void {
    imageReady.value = false
    cropError.value = '图片加载失败，请重新选择'
}

function startDrag(event: PointerEvent): void {
    if (!imageReady.value) return
    dragging.value = true
    dragStart.value = {
        x: event.clientX,
        y: event.clientY,
        offsetX: offset.value.x,
        offsetY: offset.value.y,
    }
    cropViewport.value?.setPointerCapture(event.pointerId)
}

function moveDrag(event: PointerEvent): void {
    if (!dragging.value) return
    offset.value = {
        x: dragStart.value.offsetX + event.clientX - dragStart.value.x,
        y: dragStart.value.offsetY + event.clientY - dragStart.value.y,
    }
    clampTransform()
    drawPreviewCanvas()
}

function endDrag(event: PointerEvent): void {
    dragging.value = false
    cropViewport.value?.releasePointerCapture(event.pointerId)
}

function handleWheel(event: WheelEvent): void {
    if (!imageReady.value) return
    scaleMultiplier.value += event.deltaY < 0 ? 0.1 : -0.1
    clampTransform()
    drawPreviewCanvas()
}

function sourceRect(): Rect | null {
    const frame = frameSize.value
    const natural = naturalSize.value
    if (!frame.width || !frame.height || !natural.width || !natural.height) return null
    clampTransform()

    const scale = actualScale.value
    const width = frame.width / scale
    const height = frame.height / scale
    const maxX = natural.width - width
    const maxY = natural.height - height

    if (maxX < -0.5 || maxY < -0.5) {
        scaleMultiplier.value = 1
        clampTransform()
        return sourceRect()
    }

    const x = (displaySize.value.width / 2 - frame.width / 2 - offset.value.x) / scale
    const y = (displaySize.value.height / 2 - frame.height / 2 - offset.value.y) / scale

    return {
        x: Math.min(Math.max(0, maxX), Math.max(0, x)),
        y: Math.min(Math.max(0, maxY), Math.max(0, y)),
        width: Math.min(natural.width, width),
        height: Math.min(natural.height, height),
    }
}

function rectInsideNaturalBounds(rect: Rect): boolean {
    const natural = naturalSize.value
    const epsilon = 0.5
    return (
        rect.x >= -epsilon &&
        rect.y >= -epsilon &&
        rect.width > 0 &&
        rect.height > 0 &&
        rect.x + rect.width <= natural.width + epsilon &&
        rect.y + rect.height <= natural.height + epsilon
    )
}

function drawPreviewCanvas(): void {
    const image = imageElement.value
    const canvas = previewCanvas.value
    const rect = sourceRect()
    if (!image || !canvas || !rect || !rectInsideNaturalBounds(rect)) return
    const previewWidth = props.circularPreview ? 132 : 240
    const previewHeight = Math.round(previewWidth / props.aspectRatio)
    const pixelRatio = window.devicePixelRatio || 1
    canvas.width = previewWidth * pixelRatio
    canvas.height = previewHeight * pixelRatio
    canvas.style.width = `${String(previewWidth)}px`
    canvas.style.height = `${String(previewHeight)}px`
    const context = canvas.getContext('2d')
    if (!context) return
    context.setTransform(pixelRatio, 0, 0, pixelRatio, 0, 0)
    context.clearRect(0, 0, previewWidth, previewHeight)
    context.drawImage(image, rect.x, rect.y, rect.width, rect.height, 0, 0, previewWidth, previewHeight)
}

async function confirmCrop(): Promise<void> {
    const image = imageElement.value
    let rect = sourceRect()
    if (!image || !rect || !canConfirm.value) return
    if (!rectInsideNaturalBounds(rect)) {
        clampTransform()
        rect = sourceRect()
        drawPreviewCanvas()
        if (!rect || !rectInsideNaturalBounds(rect)) {
            cropError.value = '裁剪区域已超出图片范围，请重新选择图片'
            return
        }
    }
    loading.value = true
    cropError.value = null
    try {
        const canvas = document.createElement('canvas')
        canvas.width = props.outputWidth
        canvas.height = props.outputHeight
        const context = canvas.getContext('2d')
        if (!context) throw new Error('Canvas unavailable')
        context.drawImage(image, rect.x, rect.y, rect.width, rect.height, 0, 0, props.outputWidth, props.outputHeight)
        const blob = await new Promise<Blob | null>((resolve) => {
            canvas.toBlob(resolve, props.outputMimeType, props.quality)
        })
        if (!blob) throw new Error('Blob unavailable')
        const extension = props.outputMimeType === 'image/png' ? 'png' : props.outputMimeType === 'image/webp' ? 'webp' : 'jpg'
        const fileName = props.purpose === 'avatar' ? `avatar-cropped.${extension}` : `${props.purpose}-cropped.${extension}`
        const file = new File([blob], fileName, { type: props.outputMimeType })
        const previewUrl = URL.createObjectURL(blob)
        emit('confirm', { blob, file, previewUrl, width: props.outputWidth, height: props.outputHeight })
        emit('update:modelValue', false)
    } catch {
        cropError.value = '图片裁剪失败，请重新选择图片'
    } finally {
        loading.value = false
    }
}

function cancel(): void {
    emit('cancel')
    emit('update:modelValue', false)
}

watch(
    () => [props.file, props.imageUrl] as const,
    ([file, imageUrl]) => {
        releaseObjectUrl()
        resetState()
        if (!validateFile(file)) return
        if (file) {
            objectUrl.value = URL.createObjectURL(file)
            sourceUrl.value = objectUrl.value
            return
        }
        sourceUrl.value = imageUrl
    },
    { immediate: true },
)

watch(
    () => props.modelValue,
    (open) => {
        if (open) void nextTick(syncFrameSize)
    },
)

watch(scaleMultiplier, () => {
    clampTransform()
    drawPreviewCanvas()
})

onBeforeUnmount(releaseObjectUrl)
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

            <div class="image-cropper-dialog__body">
                <div
                    class="image-cropper-dialog__frame"
                    :class="{ 'image-cropper-dialog__frame--avatar': circularPreview }"
                    :style="frameStyle"
                >
                    <div
                        ref="cropViewport"
                        class="image-cropper-dialog__viewport"
                        :class="{ 'image-cropper-dialog__viewport--avatar': circularPreview }"
                    @pointerdown.prevent="startDrag"
                    @pointermove.prevent="moveDrag"
                    @pointerup="endDrag"
                    @pointercancel="endDrag"
                    @pointerleave="endDrag"
                    @wheel.prevent="handleWheel"
                >
                        <img
                            v-if="sourceUrl"
                            ref="imageElement"
                            :src="sourceUrl"
                            alt=""
                            draggable="false"
                            class="image-cropper-dialog__image"
                            :style="imageStyle"
                            @load="handleImageLoad"
                            @error="handleImageError"
                        >
                        <div class="image-cropper-dialog__overlay" />
                    </div>
                </div>

                <aside class="image-cropper-dialog__preview">
                    <span>{{ previewLabel }}</span>
                    <div
                        class="image-cropper-dialog__preview-frame"
                        :class="{ 'image-cropper-dialog__preview-frame--circle': circularPreview }"
                        :style="{ aspectRatio: String(aspectRatio) }"
                    >
                        <canvas v-show="imageReady" ref="previewCanvas" class="image-cropper-dialog__preview-canvas" />
                    </div>
                </aside>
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
