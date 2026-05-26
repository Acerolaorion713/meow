import { computed, onMounted, ref } from 'vue'
import { getCommunityDirectory } from '@/api/community/communityRepository'
import type { CommunityCategory, CommunityCategoryId } from '@/types/community'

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
            errorMessage.value = error instanceof Error ? error.message : '社区分类加载失败'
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
