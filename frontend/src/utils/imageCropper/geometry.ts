import type {
    ImageCropperOffset,
    ImageCropperRect,
    ImageCropperSize,
} from '@/types/imageCropper'

export function clampNumber(value: number, min: number, max: number): number {
    return Math.min(max, Math.max(min, value))
}

export function getImageCropperMinScale(params: {
    viewportSize: ImageCropperSize
    naturalSize: ImageCropperSize
    overscan?: number
}): number {
    const { viewportSize, naturalSize, overscan = 1 } = params
    if (!viewportSize.width || !viewportSize.height || !naturalSize.width || !naturalSize.height) return 1
    return Math.max(viewportSize.width / naturalSize.width, viewportSize.height / naturalSize.height) * overscan
}

export function getImageCropperDisplaySize(params: {
    naturalSize: ImageCropperSize
    scale: number
}): ImageCropperSize {
    return {
        width: params.naturalSize.width * params.scale,
        height: params.naturalSize.height * params.scale,
    }
}

export function clampImageCropperOffset(params: {
    offset: ImageCropperOffset
    viewportSize: ImageCropperSize
    displaySize: ImageCropperSize
}): ImageCropperOffset {
    const { offset, viewportSize, displaySize } = params
    if (!viewportSize.width || !viewportSize.height || !displaySize.width || !displaySize.height) return offset
    const limitX = Math.max(0, (displaySize.width - viewportSize.width) / 2)
    const limitY = Math.max(0, (displaySize.height - viewportSize.height) / 2)
    return {
        x: clampNumber(offset.x, -limitX, limitX),
        y: clampNumber(offset.y, -limitY, limitY),
    }
}

export function getImageCropperSourceRect(params: {
    viewportSize: ImageCropperSize
    naturalSize: ImageCropperSize
    displaySize: ImageCropperSize
    offset: ImageCropperOffset
    scale: number
}): ImageCropperRect | null {
    const { viewportSize, naturalSize, displaySize, offset, scale } = params
    if (!viewportSize.width || !viewportSize.height || !naturalSize.width || !naturalSize.height) return null

    const width = viewportSize.width / scale
    const height = viewportSize.height / scale
    const maxX = naturalSize.width - width
    const maxY = naturalSize.height - height

    if (maxX < -0.5 || maxY < -0.5) return null

    const x = (displaySize.width / 2 - viewportSize.width / 2 - offset.x) / scale
    const y = (displaySize.height / 2 - viewportSize.height / 2 - offset.y) / scale

    return {
        x: Math.min(Math.max(0, maxX), Math.max(0, x)),
        y: Math.min(Math.max(0, maxY), Math.max(0, y)),
        width: Math.min(naturalSize.width, width),
        height: Math.min(naturalSize.height, height),
    }
}

export function rectInsideNaturalBounds(
    rect: ImageCropperRect,
    naturalSize: ImageCropperSize,
    epsilon = 0.5,
): boolean {
    return (
        rect.x >= -epsilon &&
        rect.y >= -epsilon &&
        rect.width > 0 &&
        rect.height > 0 &&
        rect.x + rect.width <= naturalSize.width + epsilon &&
        rect.y + rect.height <= naturalSize.height + epsilon
    )
}
