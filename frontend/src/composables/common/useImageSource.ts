import { onBeforeUnmount, ref, watch, type Ref } from 'vue'

export const allowedImageSourceTypes = new Set(['image/png', 'image/jpeg', 'image/webp'])

export function useImageSource(params: {
    file: Ref<File | null | undefined>
    imageUrl: Ref<string | null | undefined>
    allowedTypes?: Set<string>
    onInvalidFile?: (message: string) => void
    onSourceChange?: () => void
}) {
    const sourceUrl = ref<string | null>(null)
    const objectUrl = ref<string | null>(null)
    const allowedTypes = params.allowedTypes ?? allowedImageSourceTypes

    function releaseObjectUrl(): void {
        if (objectUrl.value) URL.revokeObjectURL(objectUrl.value)
        objectUrl.value = null
    }

    function validateFile(file: File | null | undefined): boolean {
        if (!file) return true
        if (!allowedTypes.has(file.type)) {
            params.onInvalidFile?.('仅支持 PNG、JPG、WebP 图片')
            return false
        }
        return true
    }

    watch(
        () => [params.file.value, params.imageUrl.value] as const,
        ([file, imageUrl]) => {
            releaseObjectUrl()
            params.onSourceChange?.()
            if (!validateFile(file)) return
            if (file) {
                objectUrl.value = URL.createObjectURL(file)
                sourceUrl.value = objectUrl.value
                return
            }
            sourceUrl.value = imageUrl ?? null
        },
        { immediate: true },
    )

    onBeforeUnmount(releaseObjectUrl)

    return {
        sourceUrl,
        releaseObjectUrl,
    }
}
