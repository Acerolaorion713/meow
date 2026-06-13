import { ref } from 'vue'

const LOCAL_BACKGROUND_KEY_PREFIX = 'meow.profile.localBackground'

function localBackgroundKey(userId: number | string): string {
    return `${LOCAL_BACKGROUND_KEY_PREFIX}:${String(userId)}`
}

function blobToDataUrl(blob: Blob): Promise<string> {
    return new Promise((resolve, reject) => {
        const reader = new FileReader()
        reader.addEventListener('load', () => {
            const result = reader.result
            resolve(typeof result === 'string' ? result : '')
        })
        reader.addEventListener('error', () => {
            reject(new Error('Local profile background read failed'))
        })
        reader.readAsDataURL(blob)
    })
}

export function useProfileBackground() {
    const localBackgroundUrl = ref<string | null>(null)
    const backgroundError = ref<string | null>(null)

    function loadLocalBackground(userId?: number | string): void {
        if (!userId) {
            localBackgroundUrl.value = null
            return
        }
        localBackgroundUrl.value = localStorage.getItem(localBackgroundKey(userId))
    }

    async function saveLocalBackground(userId: number | string, blob: Blob): Promise<void> {
        backgroundError.value = null
        try {
            const dataUrl = await blobToDataUrl(blob)
            localStorage.setItem(localBackgroundKey(userId), dataUrl)
            localBackgroundUrl.value = dataUrl
        } catch {
            backgroundError.value = '本地背景保存失败，请稍后重试'
        }
    }

    function resetLocalBackground(userId?: number | string): void {
        if (userId) localStorage.removeItem(localBackgroundKey(userId))
        localBackgroundUrl.value = null
        backgroundError.value = null
    }

    return {
        localBackgroundUrl,
        backgroundError,
        loadLocalBackground,
        saveLocalBackground,
        resetLocalBackground,
    }
}
