import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { adminReviewRepository } from '@/api/adminReviewRepository'
import type { AdminReviewOverviewDTO, AdminReviewPage, AdminReviewStatusFilter } from '@/types/adminReview'

export function useAdminReviews() {
    const route = useRoute()
    const router = useRouter()
    const overview = ref<AdminReviewOverviewDTO | null>(null)
    const page = ref<AdminReviewPage>({ items: [], page: 1, size: 10, total: 0, hasNext: false })
    const loading = ref(false)
    const error = ref<string | null>(null)
    const status = computed(() => String(route.query.status ?? 'ALL') as AdminReviewStatusFilter)
    const keyword = computed(() => String(route.query.keyword ?? ''))
    const currentPage = computed(() => Number(route.query.page ?? 1) || 1)

    async function load(): Promise<void> {
        loading.value = true
        error.value = null
        try {
            const [overviewData, pageData] = await Promise.all([
                adminReviewRepository.getOverview(),
                adminReviewRepository.listReviews({ reviewStatus: status.value, keyword: keyword.value, page: currentPage.value, size: 10, sort: 'SUBMITTED_DESC' }),
            ])
            overview.value = overviewData
            page.value = pageData
        } catch (caught) {
            error.value = caught instanceof Error ? caught.message : '审核列表加载失败'
        } finally {
            loading.value = false
        }
    }

    function updateFilters(patch: { status?: AdminReviewStatusFilter; keyword?: string; page?: number }): void {
        void router.push({ path: '/admin/reviews', query: { status: patch.status ?? status.value, keyword: patch.keyword ?? keyword.value, page: String(patch.page ?? currentPage.value) } })
    }

    watch([status, keyword, currentPage], () => void load(), { immediate: true })
    return { overview, page, loading, error, status, keyword, currentPage, updateFilters, load }
}
