import { computed, onMounted, ref, watch } from 'vue'
import { getCommunityList, getCommunityOverview } from '@/api/community'
import { isAuthError, mapCommunityLoadError } from '@/api/community'
import { useAuthStore } from '@/stores/auth'
import type { PageResponse } from '@/types/api'
import type {
    CommunityCardViewModel,
    CommunityListView,
    CommunityOverviewViewModel,
} from '@/types/community'

const DEFAULT_PAGE_SIZE = 24

export function useCommunityDirectory() {
    const authStore = useAuthStore()
    const activeView = ref<CommunityListView>('ALL')
    const overview = ref<CommunityOverviewViewModel>({
        communityCount: 0,
        tutorialCount: 0,
        followCount: 0,
    })
    const communities = ref<CommunityCardViewModel[]>([])
    const currentPage = ref(1)
    const pageSize = ref(DEFAULT_PAGE_SIZE)
    const total = ref(0)
    const hasNext = ref(false)
    const isLoading = ref(false)
    const errorMessage = ref<string | null>(null)
    const followedViewAuthRequired = ref(false)

    const viewTabs = [
        { id: 'ALL' as const, title: '全部社区' },
        { id: 'HOT' as const, title: '热门社区' },
        { id: 'LATEST' as const, title: '最新社区' },
        { id: 'FOLLOWED' as const, title: '我关注的' },
    ]

    const displayViewTabs = computed(() => [
        { id: 'ALL' as const, title: '全部社区' },
        { id: 'HOT' as const, title: '热门社区' },
        { id: 'LATEST' as const, title: '最新社区' },
        { id: 'FOLLOWED' as const, title: '我关注的' },
    ])

    const pageCount = computed(() => Math.max(1, Math.ceil(total.value / pageSize.value)))

    function applyPage(page: PageResponse<CommunityCardViewModel>): void {
        communities.value = page.items
        currentPage.value = page.page
        pageSize.value = page.size
        total.value = page.total
        hasNext.value = page.hasNext
    }

    async function loadOverview(): Promise<void> {
        overview.value = await getCommunityOverview()
    }

    async function loadCommunities(): Promise<void> {
        followedViewAuthRequired.value = false
        if (activeView.value === 'FOLLOWED' && !authStore.isAuthenticated) {
            communities.value = []
            total.value = 0
            hasNext.value = false
            followedViewAuthRequired.value = true
            return
        }
        const page = await getCommunityList({
            view: activeView.value,
            page: currentPage.value,
            size: pageSize.value,
        })
        applyPage(page)
    }

    async function reload(): Promise<void> {
        isLoading.value = true
        errorMessage.value = null
        const [overviewResult, communitiesResult] = await Promise.allSettled([loadOverview(), loadCommunities()])

        if (communitiesResult.status === 'rejected') {
            communities.value = []
            total.value = 0
            hasNext.value = false
            if (activeView.value === 'FOLLOWED' && isAuthError(communitiesResult.reason)) {
                followedViewAuthRequired.value = true
            } else {
                errorMessage.value = mapCommunityLoadError(communitiesResult.reason)
            }
        }

        if (overviewResult.status === 'rejected' && communitiesResult.status === 'fulfilled') {
            errorMessage.value = '社区概览加载失败'
        }

        isLoading.value = false
    }

    function changeView(view: CommunityListView): void {
        activeView.value = view
        currentPage.value = 1
    }

    function changePage(page: number): void {
        currentPage.value = page
    }

    watch([activeView, currentPage], () => {
        void reload()
    })

    watch(
        () => authStore.isAuthenticated,
        (isAuthenticated) => {
            if (isAuthenticated && activeView.value === 'FOLLOWED') {
                void reload()
            }
        },
    )

    onMounted(() => {
        void reload()
    })

    return {
        activeView,
        viewTabs: displayViewTabs,
        overview,
        communities,
        currentPage,
        pageSize,
        pageCount,
        total,
        hasNext,
        isLoading,
        errorMessage,
        followedViewAuthRequired,
        loadOverview,
        loadCommunities,
        changeView,
        changePage,
        reload,
    }
}
