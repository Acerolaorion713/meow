import { ref } from 'vue'
import { updateProfile, uploadProfileBackground } from '@/api/profile'
import type { ProfileHeaderViewModel } from '@/types/profile'

const ALLOWED_BACKGROUND_TYPES = new Set(['image/jpeg', 'image/png', 'image/webp'])
const MAX_BACKGROUND_SIZE = 5 * 1024 * 1024

export function useProfileBackground() {
    const backgroundError = ref<string | null>(null)

    function validateBackgroundFile(file: File): void {
        if (!ALLOWED_BACKGROUND_TYPES.has(file.type)) {
            throw new Error('unsupported')
        }
        if (file.size > MAX_BACKGROUND_SIZE) {
            throw new Error('too-large')
        }
    }

    async function uploadBackground(userId: number, file: File): Promise<ProfileHeaderViewModel | null> {
        backgroundError.value = null
        try {
            validateBackgroundFile(file)
            const resource = await uploadProfileBackground(userId, file)
            return await updateProfile({ profileBackgroundUrl: resource.url })
        } catch {
            backgroundError.value = 'Background upload failed. Please try again.'
            return null
        }
    }

    async function resetBackground(): Promise<ProfileHeaderViewModel | null> {
        backgroundError.value = null
        try {
            return await updateProfile({ profileBackgroundUrl: null })
        } catch {
            backgroundError.value = 'Background reset failed. Please try again.'
            return null
        }
    }

    return {
        backgroundError,
        uploadBackground,
        resetBackground,
    }
}
