import { computed, onMounted, ref } from 'vue'
import {
    batchDeleteProfileLearning,
    clearProfileLearning,
    deleteProfileLearning,
    getProfileLearning,
} from '@/api/profile'
import type { LearningStatus, ProfileLearningItemViewModel, ProfileLearningSort } from '@/types/profile'

export function useProfileLearning() {
    const items = ref<ProfileLearningItemViewModel[]>([])
    const page = ref(1)
    const size = ref(20)
    const total = ref(0)
    const hasNext = ref(false)
    const status = ref<LearningStatus | undefined>()
    const sort = ref<ProfileLearningSort>('LAST_VIEWED_DESC')
    const keyword = ref('')
    const selectedTutorialIds = ref<Set<number>>(new Set())
    const managing = ref(false)
    const loading = ref(false)
    const error = ref<string | null>(null)

    const allSelected = computed(() => items.value.length > 0 && selectedTutorialIds.value.size === items.value.length)
    const pageCount = computed(() => Math.max(1, Math.ceil(total.value / size.value)))

    async function loadLearning(nextPage = page.value): Promise<void> {
        loading.value = true
        error.value = null
        try {
            const result = await getProfileLearning({
                page: nextPage,
                size: size.value,
                status: status.value,
                sort: sort.value,
                keyword: keyword.value || undefined,
            })
            items.value = result.items
            page.value = result.page
            size.value = result.size
            total.value = result.total
            hasNext.value = result.hasNext
            selectedTutorialIds.value = new Set([...selectedTutorialIds.value].filter((id) => items.value.some((item) => item.tutorialId === id)))
        } catch (caught) {
            items.value = []
            page.value = nextPage
            total.value = 0
            hasNext.value = false
            selectedTutorialIds.value = new Set()
            error.value = caught instanceof Error ? caught.message : '学习记录加载失败'
        } finally {
            loading.value = false
        }
    }

    function toggleSelect(tutorialId: number): void {
        const next = new Set(selectedTutorialIds.value)
        if (next.has(tutorialId)) next.delete(tutorialId)
        else next.add(tutorialId)
        selectedTutorialIds.value = next
    }

    function toggleSelectAll(): void {
        selectedTutorialIds.value = allSelected.value ? new Set() : new Set(items.value.map((item) => item.tutorialId))
    }

    function clearSelection(): void {
        selectedTutorialIds.value = new Set()
    }

    async function deleteOne(tutorialId: number): Promise<void> {
        await deleteProfileLearning(tutorialId)
        await loadLearning()
    }

    async function batchDelete(): Promise<void> {
        const ids = [...selectedTutorialIds.value]
        if (!ids.length) return
        await batchDeleteProfileLearning(ids)
        clearSelection()
        await loadLearning()
    }

    async function clearAll(): Promise<void> {
        await clearProfileLearning()
        clearSelection()
        await loadLearning()
    }

    onMounted(() => {
        void loadLearning()
    })

    return {
        items,
        page,
        size,
        total,
        hasNext,
        pageCount,
        status,
        sort,
        keyword,
        selectedTutorialIds,
        managing,
        loading,
        error,
        allSelected,
        loadLearning,
        deleteOne,
        batchDelete,
        clearAll,
        toggleSelect,
        toggleSelectAll,
        clearSelection,
    }
}
