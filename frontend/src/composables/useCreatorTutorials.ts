import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { creatorRepository } from '@/api/creatorRepository'
import type { AuthoringListStatusFilter, AuthoringTutorialListItemDTO } from '@/types/creator'
import type { PageResponse } from '@/types/api'

export function useCreatorTutorials() {
    const route = useRoute()
    const router = useRouter()
    const loading = ref(false)
    const error = ref<string | null>(null)
    const page = ref<PageResponse<AuthoringTutorialListItemDTO>>({ items: [], page: 1, size: 10, total: 0, hasNext: false })

    const status = computed(() => String(route.query.status ?? 'ALL') as AuthoringListStatusFilter)
    const keyword = computed(() => String(route.query.keyword ?? ''))
    const currentPage = computed(() => Number(route.query.page ?? 1) || 1)

    async function load(): Promise<void> {
        loading.value = true
        error.value = null
        try {
            page.value = await creatorRepository.listTutorials({
                status: status.value,
                keyword: keyword.value,
                page: currentPage.value,
                size: 10,
                sort: 'UPDATED_DESC',
            })
        } catch (caught) {
            error.value = caught instanceof Error ? caught.message : '投稿列表加载失败'
        } finally {
            loading.value = false
        }
    }

    function updateFilters(patch: { status?: AuthoringListStatusFilter; keyword?: string; page?: number }): void {
        void router.push({ path: '/creator', query: { status: patch.status ?? status.value, keyword: patch.keyword ?? keyword.value, page: String(patch.page ?? currentPage.value) } })
    }

    watch([status, keyword, currentPage], () => void load(), { immediate: true })
    return { status, keyword, currentPage, page, loading, error, load, updateFilters }
}
