import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { creatorRepository } from '@/api/creator'
import type { AuthoringListStatusFilter, AuthoringStatusFilter, AuthoringTutorialListItemDTO, TutorialReviewStatus } from '@/types/creator'
import type { PageResponse } from '@/types/api'

const TUTORIAL_STATUSES: AuthoringListStatusFilter[] = ['DRAFT', 'PUBLISHED', 'ARCHIVED', 'DELETED']
const REVIEW_STATUSES: TutorialReviewStatus[] = ['DRAFT', 'PENDING_REVIEW', 'APPROVED', 'REJECTED', 'WITHDRAWN']
const FILTER_VALUES: AuthoringStatusFilter[] = ['ALL', ...TUTORIAL_STATUSES, ...REVIEW_STATUSES, 'VIDEO_PROCESSING']

export function useCreatorTutorials() {
    const route = useRoute()
    const router = useRouter()
    const loading = ref(false)
    const error = ref<string | null>(null)
    const page = ref<PageResponse<AuthoringTutorialListItemDTO>>({ items: [], page: 1, size: 10, total: 0, hasNext: false })

    const status = computed<AuthoringStatusFilter>(() => {
        const value = String(route.query.status ?? 'ALL')
        return FILTER_VALUES.includes(value as AuthoringStatusFilter) ? (value as AuthoringStatusFilter) : 'ALL'
    })
    const keyword = computed(() => String(route.query.keyword ?? ''))
    const currentPage = computed(() => Number(route.query.page ?? 1) || 1)

    async function load(): Promise<void> {
        loading.value = true
        error.value = null
        try {
            const selectedStatus: AuthoringListStatusFilter | undefined =
                TUTORIAL_STATUSES.includes(status.value as AuthoringListStatusFilter)
                    ? (status.value as AuthoringListStatusFilter)
                    : undefined
            const selectedReviewStatus =
                REVIEW_STATUSES.includes(status.value as TutorialReviewStatus)
                    ? (status.value as TutorialReviewStatus)
                    : undefined
            const result = await creatorRepository.listTutorials({
                status: selectedStatus,
                reviewStatus: selectedReviewStatus,
                keyword: keyword.value,
                page: currentPage.value,
                size: 10,
                sort: 'UPDATED_DESC',
            })
            if (status.value === 'VIDEO_PROCESSING') {
                const items = result.items.filter((item) => item.primaryVideo?.status === 'PROCESSING')
                page.value = {
                    ...result,
                    items,
                    total: items.length,
                    hasNext: false,
                }
                return
            }
            page.value = result
        } catch {
            error.value = '投稿列表加载失败，请稍后重试'
        } finally {
            loading.value = false
        }
    }

    function updateFilters(patch: { status?: AuthoringStatusFilter; keyword?: string; page?: number }): void {
        const nextStatus = patch.status ?? status.value
        void router.push({
            path: '/creator',
            query: {
                ...(nextStatus === 'ALL' ? {} : { status: nextStatus }),
                keyword: patch.keyword ?? keyword.value,
                page: String(patch.page ?? currentPage.value),
            },
        })
    }

    watch([status, keyword, currentPage], () => void load(), { immediate: true })
    return { status, keyword, currentPage, page, loading, error, load, updateFilters }
}
