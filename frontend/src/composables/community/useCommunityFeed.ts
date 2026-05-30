import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { getCommunityDetail, getCommunityTutorials } from '@/api/community/communityRepository'
import type { HomeViewMode } from '@/composables/home/useHomeFeed'
import type { CommunityDetail } from '@/types/community'
import type { HomeTutorialViewModel } from '@/types/home'

export function useCommunityFeed() {
    const route = useRoute()
    const viewMode = ref<HomeViewMode>('card')
    const expandedSummaries = ref<Record<string, boolean>>({})
    const currentCommunity = ref<CommunityDetail | null>(null)
    const communityPosts = ref<HomeTutorialViewModel[]>([])
    const isLoading = ref(false)
    const errorMessage = ref<string | null>(null)

    const communityId = computed(() => String(route.params.id ?? 'ai'))

    async function loadCommunityFeed(): Promise<void> {
        isLoading.value = true
        errorMessage.value = null
        try {
            const [detail, tutorialsResult] = await Promise.all([
                getCommunityDetail(communityId.value),
                getCommunityTutorials(communityId.value),
            ])
            currentCommunity.value = detail
            communityPosts.value = tutorialsResult.items
        } catch (error) {
            currentCommunity.value = null
            communityPosts.value = []
            errorMessage.value = error instanceof Error ? error.message : '社区内容加载失败'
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

    onMounted(() => {
        void loadCommunityFeed()
    })

    watch(communityId, () => {
        void loadCommunityFeed()
    })

    return {
        communityId,
        viewMode,
        currentCommunity,
        communityPosts,
        isLoading,
        errorMessage,
        loadCommunityFeed,
        toggleSummary,
        isSummaryOpen,
    }
}
