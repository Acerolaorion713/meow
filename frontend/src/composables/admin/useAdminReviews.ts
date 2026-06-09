import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { adminReviewRepository } from '@/api/admin'
import type { AdminReviewOverviewDTO, AdminReviewPage, AdminReviewView } from '@/types/adminReview'

export function useAdminReviews() {
    const route = useRoute()
    const router = useRouter()
    const overview = ref<AdminReviewOverviewDTO | null>(null)
    const page = ref<AdminReviewPage>({ items: [], page: 1, size: 10, total: 0, hasNext: false })
    const loading = ref(false)
    const error = ref<string | null>(null)
    const view = computed(() => String(route.query.view ?? route.query.status ?? 'ALL') as AdminReviewView)
    const keyword = computed(() => String(route.query.keyword ?? ''))
    const currentPage = computed(() => Number(route.query.page ?? 1) || 1)

    async function load(): Promise<void> {
        loading.value = true
        error.value = null
        try {
            const [overviewData, pageData] = await Promise.all([
                adminReviewRepository.getOverview(),
                adminReviewRepository.listReviews({ view: view.value, keyword: keyword.value, page: currentPage.value, size: 10, sort: 'SUBMITTED_DESC' }),
            ])
            overview.value = { ...overviewData, delistedCount: overviewData.delistedCount ?? 0 }
            page.value = pageData
        } catch {
            error.value = '审核列表加载失败，请稍后重试'
        } finally {
            loading.value = false
        }
    }

    function updateFilters(patch: { view?: AdminReviewView; keyword?: string; page?: number }): void {
        void router.push({ path: '/admin/reviews', query: { view: patch.view ?? view.value, keyword: patch.keyword ?? keyword.value, page: String(patch.page ?? currentPage.value) } })
    }

    watch([view, keyword, currentPage], () => void load(), { immediate: true })
    return { overview, page, loading, error, status: view, view, keyword, currentPage, updateFilters, load }
}
