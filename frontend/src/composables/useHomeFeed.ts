import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { getContinueLearning, getHomeCommunities, getHomeTutorials } from '@/api/home/homeRepository'
import { useAuthStore } from '@/stores/auth'
import { isMockEnabled } from '@/utils/env'
import type {
    ContinueLearningViewModel,
    HomeCommunityViewModel,
    HomeTutorialSort,
    HomeTutorialViewModel,
} from '@/types/home'

export type HomeViewMode = 'card' | 'compact'
export type HomeVideo = HomeTutorialViewModel
export type ContinueLearning = ContinueLearningViewModel
export type HomeCommunity = HomeCommunityViewModel

const tags = [
    'All',
    'Tutorials',
    'Programming',
    'Baking',
    'Design',
    'Woodworking',
    'Music',
    'Live',
    'Recently Uploaded',
]

export function useHomeFeed() {
    const route = useRoute()
    const authStore = useAuthStore()
    const useMock = isMockEnabled()
    const viewMode = ref<HomeViewMode>('card')
    const activeCategory = ref('All')
    const expandedSummaries = ref<Record<string, boolean>>({})
    const videos = ref<HomeVideo[]>([])
    const isLoading = ref(false)
    const errorMessage = ref<string | null>(null)
    const continueLearning = ref<ContinueLearningViewModel | null>(null)
    const continueLearningLoading = ref(false)
    const continueLearningError = ref<string | null>(null)
    const followedCommunities = ref<HomeCommunityViewModel[]>([])
    const trendingCommunities = ref<HomeCommunityViewModel[]>([])
    const communitiesLoading = ref(false)
    const communitiesError = ref<string | null>(null)
    const page = ref(1)
    const size = ref(20)
    const total = ref(0)
    const hasNext = ref(false)
    const keyword = ref(typeof route.query.q === 'string' ? route.query.q : '')
    const sort = ref<HomeTutorialSort>('RECOMMENDED')

    const filteredVideos = computed(() => {
        if (activeCategory.value === 'All') {
            return videos.value
        }
        return videos.value.filter((video) => video.category === activeCategory.value)
    })

    const continueWatchingVideo = computed(() => continueLearning.value)

    async function loadHomeTutorials(): Promise<void> {
        isLoading.value = true
        errorMessage.value = null
        try {
            const result = await getHomeTutorials({
                keyword: keyword.value || undefined,
                sort: sort.value,
                page: page.value,
                size: size.value,
            })
            videos.value = result.items
            page.value = result.page
            size.value = result.size
            total.value = result.total
            hasNext.value = result.hasNext
        } catch (error) {
            videos.value = []
            total.value = 0
            hasNext.value = false
            errorMessage.value = error instanceof Error ? error.message : 'Failed to load tutorials'
        } finally {
            isLoading.value = false
        }
    }

    async function loadContinueLearning(): Promise<void> {
        if (!authStore.isAuthenticated && !useMock) {
            continueLearning.value = null
            continueLearningError.value = null
            continueLearningLoading.value = false
            return
        }

        continueLearningLoading.value = true
        continueLearningError.value = null
        try {
            continueLearning.value = await getContinueLearning()
        } catch (error) {
            continueLearning.value = null
            continueLearningError.value = error instanceof Error ? error.message : 'Failed to load continue learning'
        } finally {
            continueLearningLoading.value = false
        }
    }

    async function loadHomeCommunities(): Promise<void> {
        communitiesLoading.value = true
        communitiesError.value = null
        try {
            const result = await getHomeCommunities()
            followedCommunities.value = result.followedCommunities
            trendingCommunities.value = result.trendingCommunities
        } catch (error) {
            followedCommunities.value = []
            trendingCommunities.value = []
            communitiesError.value = error instanceof Error ? error.message : 'Failed to load communities'
        } finally {
            communitiesLoading.value = false
        }
    }

    async function reloadHome(): Promise<void> {
        await Promise.all([loadHomeTutorials(), loadHomeCommunities(), loadContinueLearning()])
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

    watch(
        () => route.query.q,
        (value) => {
            keyword.value = typeof value === 'string' ? value : ''
            page.value = 1
            void loadHomeTutorials()
        },
    )

    watch(
        () => authStore.isAuthenticated,
        () => {
            void loadContinueLearning()
        },
    )

    onMounted(() => {
        void loadHomeTutorials()
        void loadHomeCommunities()
        void loadContinueLearning()
    })

    return {
        viewMode,
        tags,
        activeCategory,
        videos,
        filteredVideos,
        continueWatchingVideo,
        continueLearning,
        isLoading,
        errorMessage,
        continueLearningLoading,
        continueLearningError,
        communitiesLoading,
        communitiesError,
        page,
        size,
        total,
        hasNext,
        keyword,
        sort,
        followedCommunities,
        trendingCommunities,
        loadHomeTutorials,
        loadContinueLearning,
        loadHomeCommunities,
        reloadHome,
        toggleSummary,
        isSummaryOpen,
    }
}
