import { computed, onMounted, ref, watch, type Ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
    followPublicUser,
    getPublicUser,
    getPublicUserTutorials,
    unfollowPublicUser,
} from '@/api/profile'
import { useAuthStore } from '@/stores/auth'
import type { PublicProfileHeaderViewModel, PublicTutorialItemViewModel, PublicTutorialSort } from '@/types/profile'

export function usePublicProfile(userId: Ref<string | number>) {
    const route = useRoute()
    const router = useRouter()
    const authStore = useAuthStore()
    const profile = ref<PublicProfileHeaderViewModel | null>(null)
    const tutorials = ref<PublicTutorialItemViewModel[]>([])
    const page = ref(1)
    const size = ref(20)
    const total = ref(0)
    const hasNext = ref(false)
    const sort = ref<PublicTutorialSort>('PUBLISHED_DESC')
    const keyword = ref('')
    const loading = ref(false)
    const tutorialsLoading = ref(false)
    const followLoading = ref(false)
    const error = ref<string | null>(null)
    const pageCount = computed(() => Math.max(1, Math.ceil(total.value / size.value)))

    function resetPublicProfileState(options: { clearProfile?: boolean; clearError?: boolean } = {}): void {
        tutorials.value = []
        page.value = 1
        total.value = 0
        hasNext.value = false
        if (options.clearProfile) {
            profile.value = null
        }
        if (options.clearError) {
            error.value = null
        }
    }

    async function loadProfile(): Promise<void> {
        loading.value = true
        error.value = null
        try {
            profile.value = await getPublicUser(userId.value)
        } catch (caught) {
            profile.value = null
            error.value = caught instanceof Error ? caught.message : '公开主页加载失败'
        } finally {
            loading.value = false
        }
    }

    async function loadTutorials(nextPage = page.value): Promise<void> {
        tutorialsLoading.value = true
        error.value = null
        try {
            const result = await getPublicUserTutorials(userId.value, {
                page: nextPage,
                size: size.value,
                sort: sort.value,
                keyword: keyword.value || undefined,
            })
            tutorials.value = result.items
            page.value = result.page
            size.value = result.size
            total.value = result.total
            hasNext.value = result.hasNext
        } catch (caught) {
            tutorials.value = []
            page.value = nextPage
            total.value = 0
            hasNext.value = false
            error.value = caught instanceof Error ? caught.message : '已发布教程加载失败'
        } finally {
            tutorialsLoading.value = false
        }
    }

    async function loadPublicProfile(): Promise<void> {
        await Promise.all([loadProfile(), loadTutorials(1)])
    }

    function requireLogin(): boolean {
        if (authStore.isAuthenticated) return true
        void router.push({ path: route.path, query: { ...route.query, auth: '1', redirect: route.fullPath }, hash: route.hash })
        return false
    }

    async function toggleFollow(): Promise<void> {
        if (!profile.value || profile.value.self) return
        if (!requireLogin()) return
        followLoading.value = true
        error.value = null
        try {
            const result = profile.value.followed
                ? await unfollowPublicUser(profile.value.id)
                : await followPublicUser(profile.value.id)
            profile.value = {
                ...profile.value,
                followed: result.followed,
                stats: {
                    ...profile.value.stats,
                    followers: result.followerCount,
                },
            }
        } catch (caught) {
            error.value = caught instanceof Error ? caught.message : '关注状态更新失败'
        } finally {
            followLoading.value = false
        }
    }

    onMounted(() => {
        void loadPublicProfile()
    })

    watch(userId, () => {
        resetPublicProfileState({ clearProfile: true, clearError: true })
        void loadPublicProfile()
    })

    return {
        profile,
        tutorials,
        page,
        size,
        total,
        hasNext,
        pageCount,
        sort,
        keyword,
        loading,
        tutorialsLoading,
        followLoading,
        error,
        loadProfile,
        loadTutorials,
        loadPublicProfile,
        toggleFollow,
    }
}
