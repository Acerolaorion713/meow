import { computed, onMounted, ref } from 'vue'
import { getProfileCenter } from '@/api/profile/profileRepository'
import type { ProfileCenterViewModel } from '@/types/profile'

export type ProfileTab = 'learning' | 'notes' | 'favorites' | 'submissions' | 'settings'

export function useProfileCenter() {
    const profile = ref<ProfileCenterViewModel | null>(null)
    const activeTab = ref<ProfileTab>('learning')
    const isLoading = ref(false)
    const errorMessage = ref<string | null>(null)

    const user = computed(() => profile.value?.user ?? null)
    const learning = computed(() => profile.value?.learning ?? [])
    const notes = computed(() => profile.value?.notes ?? [])
    const favorites = computed(() => profile.value?.favorites ?? [])
    const submissions = computed(() => profile.value?.submissions ?? [])
    const settings = computed(() => profile.value?.settings ?? null)

    async function loadProfile(): Promise<void> {
        isLoading.value = true
        errorMessage.value = null
        try {
            profile.value = await getProfileCenter()
        } catch (error) {
            errorMessage.value = error instanceof Error ? error.message : '\u4e2a\u4eba\u4e2d\u5fc3\u52a0\u8f7d\u5931\u8d25'
        } finally {
            isLoading.value = false
        }
    }

    onMounted(() => {
        void loadProfile()
    })

    return {
        profile,
        activeTab,
        isLoading,
        errorMessage,
        user,
        learning,
        notes,
        favorites,
        submissions,
        settings,
        loadProfile,
    }
}
