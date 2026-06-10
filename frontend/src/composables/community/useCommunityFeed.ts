import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { interactionApi } from '@/api/canvas'
import {
    followCommunity,
    getCommunityDetail,
    getCommunityTutorials,
    mapCommunityLoadError,
    unfollowCommunity,
} from '@/api/community'
import type { HomeViewMode } from '@/composables/home'
import { useAuthStore } from '@/stores/auth'
import type { CommunitySidebarViewModel } from '@/types/community'
import type { HomeTutorialSort, HomeTutorialViewModel } from '@/types/home'
import { formatCompactNumber } from '@/utils/format'

const DEFAULT_PAGE_SIZE = 20
const sortOptions: { label: string; value: HomeTutorialSort }[] = [
    { label: '推荐', value: 'RECOMMENDED' },
    { label: '热门', value: 'HOT' },
    { label: '最新', value: 'LATEST' },
]

export function useCommunityFeed() {
    const route = useRoute()
    const router = useRouter()
    const authStore = useAuthStore()
    const viewMode = ref<HomeViewMode>('card')
    const activeSort = ref<HomeTutorialSort>('RECOMMENDED')
    const expandedSummaries = ref<Record<string, boolean>>({})
    const currentCommunity = ref<CommunitySidebarViewModel | null>(null)
    const communityTutorials = ref<HomeTutorialViewModel[]>([])
    const currentPage = ref(1)
    const pageSize = ref(DEFAULT_PAGE_SIZE)
    const total = ref(0)
    const hasNext = ref(false)
    const isLoading = ref(false)
    const hasLoadedOnce = ref(false)
    const isFollowLoading = ref(false)
    const errorMessage = ref<string | null>(null)

    const communityIdOrSlug = computed(() => String(route.params.id ?? route.params.slug ?? ''))
    const pageCount = computed(() => Math.max(1, Math.ceil(total.value / pageSize.value)))

    function resetCommunityState(options: { clearCommunity?: boolean; clearError?: boolean } = {}): void {
        expandedSummaries.value = {}
        communityTutorials.value = []
        total.value = 0
        hasNext.value = false
        hasLoadedOnce.value = false
        if (options.clearCommunity) {
            currentCommunity.value = null
        }
        if (options.clearError) {
            errorMessage.value = null
        }
    }

    async function loadCommunityFeed(): Promise<void> {
        if (!communityIdOrSlug.value) {
            resetCommunityState({ clearCommunity: true, clearError: false })
            errorMessage.value = '社区不存在或已不可访问'
            return
        }

        isLoading.value = true
        errorMessage.value = null
        try {
            const [detail, tutorialsResult] = await Promise.all([
                getCommunityDetail(communityIdOrSlug.value),
                getCommunityTutorials(communityIdOrSlug.value, {
                    page: currentPage.value,
                    size: pageSize.value,
                    sort: activeSort.value,
                }),
            ])
            currentCommunity.value = detail
            communityTutorials.value = tutorialsResult.items
            currentPage.value = tutorialsResult.page
            pageSize.value = tutorialsResult.size
            total.value = tutorialsResult.total
            hasNext.value = tutorialsResult.hasNext
            hasLoadedOnce.value = true
        } catch (error) {
            resetCommunityState({ clearCommunity: true, clearError: false })
            errorMessage.value = mapCommunityLoadError(error)
        } finally {
            isLoading.value = false
        }
    }

    function toggleSummary(id: string | number): void {
        const key = String(id)
        expandedSummaries.value = {
            ...expandedSummaries.value,
            [key]: !expandedSummaries.value[key],
        }
    }

    function isSummaryOpen(id: string | number): boolean {
        return Boolean(expandedSummaries.value[String(id)])
    }

    async function toggleFollow(): Promise<void> {
        if (!currentCommunity.value) return

        const community = currentCommunity.value
        isFollowLoading.value = true

        try {
            const result = community.followed
                ? await unfollowCommunity(community.slug)
                : await followCommunity(community.slug)

            currentCommunity.value = {
                ...community,
                followed: result.followed,
                followerCount: result.followerCount,
                followerLabel: `${formatCompactNumber(result.followerCount)} 关注`,
            }
        } finally {
            isFollowLoading.value = false
        }
    }

    async function requireAuthForInteraction(): Promise<boolean> {
        if (authStore.isAuthenticated) return true

        await router.push({
            path: route.path,
            query: { ...route.query, auth: '1', redirect: route.fullPath },
            hash: route.hash,
        })
        return false
    }

    async function toggleTutorialLike(tutorialId: string | number): Promise<void> {
        if (!(await requireAuthForInteraction())) return

        const tutorial = communityTutorials.value.find((item) => String(item.id) === String(tutorialId))
        if (!tutorial) return

        const result = tutorial.liked
            ? await interactionApi.unlikeTutorial(tutorialId)
            : await interactionApi.likeTutorial(tutorialId)
        tutorial.liked = result.liked
        tutorial.likeCount = result.likeCount
        tutorial.likes = formatCompactNumber(result.likeCount)
    }

    async function toggleTutorialSave(tutorialId: string | number): Promise<void> {
        if (!(await requireAuthForInteraction())) return

        const tutorial = communityTutorials.value.find((item) => String(item.id) === String(tutorialId))
        if (!tutorial) return

        const result = tutorial.saved
            ? await interactionApi.unsaveTutorial(tutorialId)
            : await interactionApi.saveTutorial(tutorialId)
        tutorial.saved = result.saved
        tutorial.saveCount = result.saveCount
    }

    function setPage(page: number): void {
        currentPage.value = page
    }

    async function updateActiveSort(value: HomeTutorialSort): Promise<void> {
        if (activeSort.value === value) return
        activeSort.value = value
        if (currentPage.value !== 1) {
            currentPage.value = 1
            return
        }
        currentPage.value = 1
        await loadCommunityFeed()
    }

    onMounted(() => {
        void loadCommunityFeed()
    })

    watch(communityIdOrSlug, () => {
        currentPage.value = 1
        resetCommunityState({ clearCommunity: true, clearError: true })
        void loadCommunityFeed()
    })

    watch(currentPage, () => {
        void loadCommunityFeed()
    })

    return {
        communityIdOrSlug,
        viewMode,
        sortOptions,
        activeSort,
        currentCommunity,
        communityTutorials,
        currentPage,
        pageSize,
        pageCount,
        total,
        hasNext,
        isLoading,
        hasLoadedOnce,
        isFollowLoading,
        errorMessage,
        loadCommunityFeed,
        toggleFollow,
        toggleTutorialLike,
        toggleTutorialSave,
        updateActiveSort,
        setPage,
        toggleSummary,
        isSummaryOpen,
    }
}
