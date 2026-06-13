import type {
    CropPurpose,
    ImageCropperOutputMimeType,
    ImageCropperRect,
} from '@/types/imageCropper'

export function drawImageCropToCanvas(params: {
    image: HTMLImageElement
    canvas: HTMLCanvasElement
    rect: ImageCropperRect
    width: number
    height: number
    circular?: boolean
    pixelRatio?: number
}): void {
    const { image, canvas, rect, width, height, circular = false, pixelRatio = window.devicePixelRatio || 1 } = params
    canvas.width = Math.max(1, Math.round(width * pixelRatio))
    canvas.height = Math.max(1, Math.round(height * pixelRatio))
    canvas.style.width = `${String(width)}px`
    canvas.style.height = `${String(height)}px`
    const context = canvas.getContext('2d')
    if (!context) return
    context.setTransform(pixelRatio, 0, 0, pixelRatio, 0, 0)
    context.clearRect(0, 0, width, height)
    context.save()
    if (circular) {
        const radius = Math.min(width, height) / 2
        context.beginPath()
        context.arc(width / 2, height / 2, radius, 0, Math.PI * 2)
        context.clip()
    }
    context.drawImage(image, rect.x, rect.y, rect.width, rect.height, 0, 0, width, height)
    context.restore()
}

export function canvasToBlob(
    canvas: HTMLCanvasElement,
    mimeType: ImageCropperOutputMimeType,
    quality?: number,
): Promise<Blob> {
    return new Promise((resolve, reject) => {
        canvas.toBlob((blob) => {
            if (blob) {
                resolve(blob)
                return
            }
            reject(new Error('Blob unavailable'))
        }, mimeType, quality)
    })
}

export function getImageCropperFileExtension(
    mimeType: ImageCropperOutputMimeType,
): 'png' | 'jpg' | 'webp' {
    if (mimeType === 'image/png') return 'png'
    if (mimeType === 'image/webp') return 'webp'
    return 'jpg'
}

export function createCroppedImageFile(params: {
    blob: Blob
    purpose: CropPurpose
    mimeType: ImageCropperOutputMimeType
}): File {
    const { blob, purpose, mimeType } = params
    const extension = getImageCropperFileExtension(mimeType)
    const fileName = purpose === 'avatar' ? `avatar-cropped.${extension}` : `${purpose}-cropped.${extension}`
    return new File([blob], fileName, { type: mimeType })
}
