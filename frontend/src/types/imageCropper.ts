export type CropPurpose =
    | 'avatar'
    | 'profile-background'
    | 'community-cover'
    | 'tutorial-cover'

export interface ImageCropperConfirmPayload {
    blob: Blob
    file: File
    previewUrl: string
    width: number
    height: number
}

export interface ImageCropperRect {
    x: number
    y: number
    width: number
    height: number
}

export interface ImageCropperSize {
    width: number
    height: number
}

export interface ImageCropperOffset {
    x: number
    y: number
}

export type ImageCropperOutputMimeType =
    | 'image/png'
    | 'image/jpeg'
    | 'image/webp'

export interface ImageCropperDialogProps {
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
}

export interface ImageCropperDialogEmit {
    (event: 'update:modelValue', value: boolean): void
    (event: 'confirm', payload: ImageCropperConfirmPayload): void
    (event: 'cancel'): void
}
