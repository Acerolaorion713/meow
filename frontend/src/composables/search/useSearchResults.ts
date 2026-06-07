import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { searchRepository } from '@/api/search'
import type { SearchQuery, SearchSort, SearchType, SearchViewModel } from '@/types/search'
import type { PageResponse } from '@/types/api'

const TYPE_VALUES: SearchType[] = ['ALL', 'TUTORIAL', 'USER', 'COMMUNITY']
const SORT_VALUES: SearchSort[] = ['RELEVANCE', 'LATEST', 'HOT']

export function useSearchResults() {
    const route = useRoute()
    const router = useRouter()
    const loading = ref(false)
    const error = ref<string | null>(null)
    const page = ref<PageResponse<unknown>>({ items: [], page: 1, size: 20, total: 0, hasNext: false })
    const view = ref<SearchViewModel>({ tutorials: [], users: [], communities: [], raw: [] })

    const query = computed<SearchQuery>(() => {
        const type = TYPE_VALUES.includes(route.query.type as SearchType) ? (route.query.type as SearchType) : 'ALL'
        const sort = SORT_VALUES.includes(route.query.sort as SearchSort) ? (route.query.sort as SearchSort) : 'RELEVANCE'
        return {
            q: String(route.query.q ?? ''),
            type,
            sort,
            page: Number(route.query.page ?? 1) || 1,
            size: 20,
        }
    })

    async function load(): Promise<void> {
        loading.value = true
        error.value = null
        try {
            const result = await searchRepository(query.value)
            page.value = {
                items: result.response.items,
                page: result.response.page,
                size: result.response.size,
                total: result.response.total,
                hasNext: result.response.hasNext,
            } as PageResponse<unknown>
            view.value = result.view
        } catch {
            page.value = { items: [], page: 1, size: query.value.size, total: 0, hasNext: false }
            view.value = { tutorials: [], users: [], communities: [], raw: [] }
            error.value = '搜索失败，请稍后重试'
        } finally {
            loading.value = false
        }
    }

    function updateQuery(patch: Partial<SearchQuery>): void {
        void router.push({
            path: '/search',
            query: {
                q: patch.q ?? query.value.q,
                type: patch.type ?? query.value.type,
                sort: patch.sort ?? query.value.sort,
                page: String(patch.page ?? query.value.page),
            },
        })
    }

    watch(query, () => void load(), { immediate: true })

    return { query, page, view, loading, error, load, updateQuery }
}
