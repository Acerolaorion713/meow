import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { getCommunityDirectory, getCommunityTutorials } from '@/api/community/communityRepository'
import type { HomeViewMode } from '@/composables/useHomeFeed'
import type { HomeTutorialViewModel } from '@/types/home'
import type {
    CommunityCategory,
    CommunityCategoryId,
    CommunityDetail,
    CommunitySummary,
} from '@/types/community'

const fallbackCommunity: CommunityDetail = {
    id: 'reactjs',
    name: 'r/reactjs',
    description: '关于 React 生态的开发与学习指南。',
    members: '345K',
    icon: 'R',
    tone: 'blue',
    online: '1.2K',
    createdAt: 'Created Sep 2012',
    rules: [
        'Be respectful to others.',
        'No self-promotion without context.',
        'Keep discussions on-topic.',
        'Search before posting duplicate questions.',
    ],
}

const defaultDirectory = {
    categories: [] as CommunityCategory[],
    defaults: {
        online: fallbackCommunity.online,
        createdAt: fallbackCommunity.createdAt,
        rules: fallbackCommunity.rules,
    },
}

function allCommunities(categories: CommunityCategory[]): CommunitySummary[] {
    return categories.flatMap((category) => category.communities)
}

function toCommunityDetail(
    community: CommunitySummary | undefined,
    defaults = defaultDirectory.defaults,
): CommunityDetail {
    return {
        ...(community ?? fallbackCommunity),
        online: defaults.online,
        createdAt: defaults.createdAt,
        rules: defaults.rules,
    }
}

export function useCommunityDirectory() {
    const activeCategory = ref<CommunityCategoryId>('all')
    const expandedCategories = ref<Record<string, boolean>>({})
    const categories = ref<CommunityCategory[]>([])
    const isLoading = ref(false)
    const errorMessage = ref<string | null>(null)

    const categoryTabs = computed(() => [
        { id: 'all' as CommunityCategoryId, title: '全部' },
        ...categories.value.map((category) => ({ id: category.id, title: category.title })),
    ])

    const visibleCategories = computed(() => {
        if (activeCategory.value === 'all') return categories.value
        return categories.value.filter((category) => category.id === activeCategory.value)
    })

    async function loadDirectory(): Promise<void> {
        isLoading.value = true
        errorMessage.value = null
        try {
            const result = await getCommunityDirectory()
            categories.value = result.categories
        } catch (error) {
            categories.value = []
            errorMessage.value =
                error instanceof Error ? error.message : 'Failed to load community categories'
        } finally {
            isLoading.value = false
        }
    }

    function toggleCategory(id: string): void {
        expandedCategories.value = {
            ...expandedCategories.value,
            [id]: !expandedCategories.value[id],
        }
    }

    function isCategoryExpanded(id: string): boolean {
        return activeCategory.value !== 'all' || Boolean(expandedCategories.value[id])
    }

    onMounted(() => {
        void loadDirectory()
    })

    return {
        activeCategory,
        categoryTabs,
        visibleCategories,
        expandedCategories,
        isLoading,
        errorMessage,
        loadDirectory,
        toggleCategory,
        isCategoryExpanded,
    }
}

export function useCommunityFeed() {
    const route = useRoute()
    const viewMode = ref<HomeViewMode>('card')
    const expandedSummaries = ref<Record<string, boolean>>({})
    const categories = ref<CommunityCategory[]>([])
    const directoryDefaults = ref(defaultDirectory.defaults)
    const communityPosts = ref<HomeTutorialViewModel[]>([])
    const isLoading = ref(false)
    const errorMessage = ref<string | null>(null)

    const currentCommunity = computed(() => {
        const id = String(route.params.id ?? fallbackCommunity.id)
        const community = allCommunities(categories.value).find((item) => item.id === id)
        return toCommunityDetail(community, directoryDefaults.value)
    })

    async function loadCommunityFeed(): Promise<void> {
        isLoading.value = true
        errorMessage.value = null
        try {
            const [directoryResult, tutorialsResult] = await Promise.all([
                getCommunityDirectory(),
                getCommunityTutorials(),
            ])
            categories.value = directoryResult.categories
            directoryDefaults.value = directoryResult.defaults
            communityPosts.value = tutorialsResult.items
        } catch (error) {
            categories.value = []
            communityPosts.value = []
            errorMessage.value =
                error instanceof Error ? error.message : 'Failed to load community feed'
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

    return {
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
