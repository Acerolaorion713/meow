import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { followCommunityApi, unfollowCommunityApi } from '@/api/communityApi'
import { getContinueLearning, getHomeCommunities, getHomeTutorials } from '@/api/home/homeRepository'
import { interactionApi } from '@/api/interactionApi'
import { useAuthStore } from '@/stores/auth'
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

const sortOptions: { label: string; value: HomeTutorialSort }[] = [
    { label: '推荐', value: 'RECOMMENDED' },
    { label: '热门', value: 'HOT' },
    { label: '最新', value: 'LATEST' },
]

function formatCompactNumber(value: number): string {
    return Intl.NumberFormat('zh-CN', { notation: 'compact', maximumFractionDigits: 1 }).format(value)
}

export function useHomeFeed() {
    const route = useRoute()
    const router = useRouter()
    const authStore = useAuthStore()
    const viewMode = ref<HomeViewMode>('card')
    const activeSort = ref<HomeTutorialSort>('RECOMMENDED')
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
    const sort = activeSort
    const filteredVideos = computed(() => videos.value)

    const continueWatchingVideo = computed(() => continueLearning.value)

    async function loadHomeTutorials(): Promise<void> {
        isLoading.value = true
        errorMessage.value = null
        try {
            const result = await getHomeTutorials({
                keyword: keyword.value || undefined,
                sort: activeSort.value,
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
        if (!authStore.isAuthenticated) {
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

    async function updateActiveSort(value: HomeTutorialSort): Promise<void> {
        if (activeSort.value === value) return
        activeSort.value = value
        page.value = 1
        await loadHomeTutorials()
    }

    async function toggleTutorialLike(tutorialId: string | number): Promise<void> {
        if (!authStore.isAuthenticated) {
            await router.push({ path: route.path, query: { ...route.query, auth: '1', redirect: route.fullPath }, hash: route.hash })
            return
        }
        const video = videos.value.find((item) => String(item.id) === String(tutorialId))
        if (!video) return

        const result = video.liked
            ? await interactionApi.unlikeTutorial(tutorialId)
            : await interactionApi.likeTutorial(tutorialId)
        video.liked = result.liked
        video.likeCount = result.likeCount
        video.likes = formatCompactNumber(result.likeCount)
    }

    async function toggleTutorialSave(tutorialId: string | number): Promise<void> {
        if (!authStore.isAuthenticated) {
            await router.push({ path: route.path, query: { ...route.query, auth: '1', redirect: route.fullPath }, hash: route.hash })
            return
        }
        const video = videos.value.find((item) => String(item.id) === String(tutorialId))
        if (!video) return

        const result = video.saved
            ? await interactionApi.unsaveTutorial(tutorialId)
            : await interactionApi.saveTutorial(tutorialId)
        video.saved = result.saved
        video.saveCount = result.saveCount
    }

    async function toggleCommunityFollow(communityIdOrSlug: string | number): Promise<void> {
        if (!authStore.isAuthenticated) {
            await router.push({ path: route.path, query: { ...route.query, auth: '1', redirect: route.fullPath }, hash: route.hash })
            return
        }

        const allCommunities = [...followedCommunities.value, ...trendingCommunities.value]
        const community = allCommunities.find(
            (item) => String(item.id) === String(communityIdOrSlug) || item.slug === String(communityIdOrSlug),
        )
        if (!community) return

        const result = community.followed
            ? await unfollowCommunityApi(community.slug || community.id)
            : await followCommunityApi(community.slug || community.id)

        for (const item of allCommunities) {
            if (String(item.id) === String(result.communityId) || item.slug === community.slug) {
                item.followed = result.followed
                item.memberCount = result.followerCount
                item.memberLabel = `${formatCompactNumber(result.followerCount)} 位关注`
            }
        }
        if (!result.followed) {
            followedCommunities.value = followedCommunities.value.filter(
                (item) => String(item.id) !== String(result.communityId) && item.slug !== community.slug,
            )
        } else if (!followedCommunities.value.some((item) => String(item.id) === String(result.communityId))) {
            followedCommunities.value = [community, ...followedCommunities.value].slice(0, 8)
        }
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
            void loadHomeCommunities()
        },
    )

    onMounted(() => {
        void loadHomeTutorials()
        void loadHomeCommunities()
        void loadContinueLearning()
    })

    return {
        viewMode,
        sortOptions,
        activeSort,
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
        updateActiveSort,
        toggleTutorialLike,
        toggleTutorialSave,
        toggleCommunityFollow,
        toggleSummary,
        isSummaryOpen,
    }
}
