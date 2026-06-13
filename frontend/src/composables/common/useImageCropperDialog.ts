import { computed, nextTick, onBeforeUnmount, onMounted, ref, toRef, watch } from 'vue'
import { useImageSource } from '@/composables/common/useImageSource'
import type {
    ImageCropperDialogEmit,
    ImageCropperDialogProps,
    ImageCropperRect,
} from '@/types/imageCropper'
import {
    canvasToBlob,
    createCroppedImageFile,
    drawImageCropToCanvas,
} from '@/utils/imageCropper/canvas'
import {
    clampImageCropperOffset,
    clampNumber,
    getImageCropperDisplaySize,
    getImageCropperMinScale,
    getImageCropperSourceRect,
    rectInsideNaturalBounds as isRectInsideNaturalBounds,
} from '@/utils/imageCropper/geometry'

export function useImageCropperDialog(
    props: Readonly<ImageCropperDialogProps>,
    emit: ImageCropperDialogEmit,
) {
    const cropViewport = ref<HTMLElement | null>(null)
    const imageElement = ref<HTMLImageElement | null>(null)
    const mainCanvas = ref<HTMLCanvasElement | null>(null)
    const imageReady = ref(false)
    const loading = ref(false)
    const cropError = ref<string | null>(null)
    const qualityWarning = ref<string | null>(null)
    const naturalSize = ref({ width: 0, height: 0 })
    const viewportSize = ref({ width: 0, height: 0 })
    const scaleMultiplier = ref(1)
    const offset = ref({ x: 0, y: 0 })
    const dragging = ref(false)
    const dragStart = ref({ x: 0, y: 0, offsetX: 0, offsetY: 0 })
    let viewportResizeObserver: ResizeObserver | null = null

    const dialogTitle = computed(() => props.title ?? (props.purpose === 'avatar' ? '调整头像' : '调整图片'))
    const isAvatarCrop = computed(() => props.purpose === 'avatar')
    const frameStyle = computed(() => ({ aspectRatio: isAvatarCrop.value ? '1 / 1' : String(props.aspectRatio) }))
    const actualScale = computed(() => getMinScale() * scaleMultiplier.value)
    const displaySize = computed(() => getImageCropperDisplaySize({ naturalSize: naturalSize.value, scale: actualScale.value }))
    const canConfirm = computed(() => imageReady.value && !loading.value && !cropError.value)
    const { sourceUrl } = useImageSource({
        file: toRef(props, 'file'),
        imageUrl: toRef(props, 'imageUrl'),
        onInvalidFile: (message) => {
            cropError.value = message
        },
        onSourceChange: resetState,
    })

    function resetState(): void {
        scaleMultiplier.value = getDefaultScaleMultiplier()
        offset.value = { x: 0, y: 0 }
        naturalSize.value = { width: 0, height: 0 }
        viewportSize.value = { width: 0, height: 0 }
        imageReady.value = false
        loading.value = false
        cropError.value = null
        qualityWarning.value = null
    }

    function getDefaultScaleMultiplier(): number {
        return isAvatarCrop.value ? 1.08 : 1
    }

    function getCurrentOverscan(): number {
        return isAvatarCrop.value ? 1.03 : 1
    }

    function getMinScale(): number {
        return getImageCropperMinScale({
            viewportSize: viewportSize.value,
            naturalSize: naturalSize.value,
            overscan: getCurrentOverscan(),
        })
    }

    function clampScale(): void {
        scaleMultiplier.value = clampNumber(scaleMultiplier.value, 1, 5)
    }

    function clampOffset(): void {
        offset.value = clampImageCropperOffset({
            offset: offset.value,
            viewportSize: viewportSize.value,
            displaySize: displaySize.value,
        })
    }

    function clampTransform(): void {
        clampScale()
        clampOffset()
    }

    function clampAndRedraw(): void {
        clampTransform()
        drawCropCanvases()
    }

    function resetCrop(): void {
        scaleMultiplier.value = getDefaultScaleMultiplier()
        offset.value = { x: 0, y: 0 }
        clampAndRedraw()
    }

    function syncViewportSize(): void {
        const rect = cropViewport.value?.getBoundingClientRect()
        if (!rect) return
        viewportSize.value = { width: rect.width, height: rect.height }
        clampAndRedraw()
    }

    function ensureViewportResizeObserver(): void {
        viewportResizeObserver ??= new ResizeObserver(() => {
            syncViewportSize()
        })
        if (cropViewport.value) viewportResizeObserver.observe(cropViewport.value)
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
            syncViewportSize()
            resetCrop()
            imageReady.value = true
            drawCropCanvases()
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
        clampAndRedraw()
    }

    function endDrag(event: PointerEvent): void {
        dragging.value = false
        cropViewport.value?.releasePointerCapture(event.pointerId)
        clampAndRedraw()
    }

    function handleWheel(event: WheelEvent): void {
        if (!imageReady.value) return
        scaleMultiplier.value += event.deltaY < 0 ? 0.1 : -0.1
        clampAndRedraw()
    }

    function sourceRect(): ImageCropperRect | null {
        if (!viewportSize.value.width || !viewportSize.value.height || !naturalSize.value.width || !naturalSize.value.height) return null
        clampTransform()

        const rect = getImageCropperSourceRect({
            viewportSize: viewportSize.value,
            naturalSize: naturalSize.value,
            displaySize: displaySize.value,
            offset: offset.value,
            scale: actualScale.value,
        })
        if (!rect) {
            scaleMultiplier.value = getDefaultScaleMultiplier()
            clampTransform()
            return sourceRect()
        }

        return rect
    }

    function rectInsideNaturalBounds(rect: ImageCropperRect): boolean {
        return isRectInsideNaturalBounds(rect, naturalSize.value)
    }

    function drawCropToCanvas(canvas: HTMLCanvasElement, width: number, height: number, circular = false): void {
        const image = imageElement.value
        const rect = sourceRect()
        if (!image || !rect || !rectInsideNaturalBounds(rect)) return
        drawImageCropToCanvas({ image, canvas, rect, width, height, circular })
    }

    function drawCropCanvases(): void {
        if (mainCanvas.value && viewportSize.value.width && viewportSize.value.height) {
            drawCropToCanvas(mainCanvas.value, viewportSize.value.width, viewportSize.value.height, isAvatarCrop.value)
        }
    }

    async function confirmCrop(): Promise<void> {
        const image = imageElement.value
        let rect = sourceRect()
        if (!image || !rect || !canConfirm.value) return
        if (!rectInsideNaturalBounds(rect)) {
            clampTransform()
            rect = sourceRect()
            drawCropCanvases()
            if (!rect || !rectInsideNaturalBounds(rect)) {
                cropError.value = '裁剪区域已超出图片范围，请重新选择图片'
                return
            }
        }
        loading.value = true
        cropError.value = null
        try {
            const mimeType = props.outputMimeType ?? 'image/jpeg'
            const quality = props.quality ?? 0.9
            const canvas = document.createElement('canvas')
            canvas.width = props.outputWidth
            canvas.height = props.outputHeight
            const context = canvas.getContext('2d')
            if (!context) throw new Error('Canvas unavailable')
            context.drawImage(image, rect.x, rect.y, rect.width, rect.height, 0, 0, props.outputWidth, props.outputHeight)
            const blob = await canvasToBlob(canvas, mimeType, quality)
            const file = createCroppedImageFile({ blob, purpose: props.purpose, mimeType })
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
        () => props.modelValue,
        (open) => {
            if (open) {
                void nextTick(() => {
                    ensureViewportResizeObserver()
                    syncViewportSize()
                })
            }
        },
    )

    watch(scaleMultiplier, () => {
        clampAndRedraw()
    })

    onMounted(() => {
        ensureViewportResizeObserver()
        window.addEventListener('resize', syncViewportSize)
    })

    onBeforeUnmount(() => {
        viewportResizeObserver?.disconnect()
        viewportResizeObserver = null
        window.removeEventListener('resize', syncViewportSize)
    })

    return {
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
    }
}
