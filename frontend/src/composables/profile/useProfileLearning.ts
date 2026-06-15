import { computed, ref } from 'vue'
import {
    batchDeleteProfileLearning,
    clearProfileLearning,
    deleteProfileLearning,
    getProfileLearning,
} from '@/api/profile'
import type { LearningStatus, ProfileLearningItemViewModel, ProfileLearningSort } from '@/types/profile'

const PROFILE_LEARNING_PAGE_SIZE = 5

export function useProfileLearning(refreshProfile?: () => Promise<void>) {
    const items = ref<ProfileLearningItemViewModel[]>([])
    const page = ref(1)
    const size = ref(PROFILE_LEARNING_PAGE_SIZE)
    const total = ref(0)
    const hasNext = ref(false)
    const status = ref<LearningStatus | undefined>()
    const sort = ref<ProfileLearningSort>('LAST_VIEWED_DESC')
    const keyword = ref('')
    const selectedTutorialIds = ref<Set<number>>(new Set())
    const managing = ref(false)
    const loading = ref(false)
    const loaded = ref(false)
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
            items.value = result.items.slice(0, size.value)
            page.value = result.page
            total.value = result.total
            hasNext.value = result.hasNext
            loaded.value = true
            selectedTutorialIds.value = new Set([...selectedTutorialIds.value].filter((id) => items.value.some((item) => item.tutorialId === id)))
        } catch {
            items.value = []
            page.value = nextPage
            total.value = 0
            hasNext.value = false
            selectedTutorialIds.value = new Set()
            error.value = '学习记录加载失败，请稍后重试'
        } finally {
            loading.value = false
        }
    }

    async function loadOnce(): Promise<void> {
        if (loaded.value || loading.value) return
        await loadLearning(1)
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
        await refreshProfile?.()
    }

    async function batchDelete(): Promise<void> {
        const ids = [...selectedTutorialIds.value]
        if (!ids.length) return
        await batchDeleteProfileLearning(ids)
        clearSelection()
        await loadLearning()
        await refreshProfile?.()
    }

    async function clearAll(): Promise<void> {
        await clearProfileLearning()
        clearSelection()
        await loadLearning()
        await refreshProfile?.()
    }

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
        loaded,
        error,
        allSelected,
        loadLearning,
        loadOnce,
        deleteOne,
        batchDelete,
        clearAll,
        toggleSelect,
        toggleSelectAll,
        clearSelection,
    }
}
