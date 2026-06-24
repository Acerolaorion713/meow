<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { adminReviewRepository } from '@/api/admin'
import { useAdminReviews } from '@/composables/admin'
import { getApiErrorMessage } from '@/utils/api'
import { resolveFileUrl } from '@/utils/fileUrl'
import type { AdminReviewListItemDTO, AdminReviewView } from '@/types/adminReview'
import { PLACEHOLDER_COVER } from '@/config/assets'
import AppPagination from '@/components/common/AppPagination.vue'
import SearchHistoryCombobox from '@/components/common/SearchHistoryCombobox.vue'
import { useSearchHistory } from '@/composables/common'
import '@/styles/admin-review.scss'

const keywordDraft = ref('')
const router = useRouter()
const { overview, page, loading, error, status, currentPage, updateFilters, load } = useAdminReviews()
const {
    history: adminSearchHistory,
    addHistory: addAdminSearchHistory,
    removeHistory: removeAdminSearchHistory,
    clearHistory: clearAdminSearchHistory,
} = useSearchHistory('meow-search-history:admin-reviews')
const tabs: { value: AdminReviewView; label: string }[] = [
    { value: 'ALL', label: '全部' },
    { value: 'PENDING_REVIEW', label: '未审核' },
    { value: 'APPROVED', label: '已通过' },
    { value: 'REJECTED', label: '未通过' },
    { value: 'DELISTED', label: '已下架' },
]

const statCards = [
    { key: 'pendingCount', label: '未审核', icon: 'mdi-shield-alert-outline', className: 'admin-stat--pending' },
    { key: 'approvedCount', label: '已通过', icon: 'mdi-check-circle-outline', className: 'admin-stat--approved' },
    { key: 'rejectedCount', label: '未通过', icon: 'mdi-close-circle-outline', className: 'admin-stat--rejected' },
    { key: 'delistedCount', label: '已下架', icon: 'mdi-delete-clock-outline', className: 'admin-stat--delisted' },
] as const
const notification = reactive({
    show: false,
    color: 'success',
    message: '',
})
const delistDialog = reactive({
    show: false,
    tutorialId: null as string | number | null,
    reason: '',
    loading: false,
})
const restoreDialog = reactive({
    show: false,
    tutorialId: null as string | number | null,
    loading: false,
})

function statusLabel(item: AdminReviewListItemDTO): string {
    const labels: Record<AdminReviewListItemDTO['reviewStatus'], string> = {
        PENDING_REVIEW: '未审核',
        APPROVED: '已通过',
        REJECTED: '未通过',
    }
    if (canAdminRestore(item)) return '已下架'
    return labels[item.reviewStatus]
}

function statusClass(item: AdminReviewListItemDTO): string {
    const classes: Record<AdminReviewListItemDTO['reviewStatus'], string> = {
        PENDING_REVIEW: 'admin-status--pending',
        APPROVED: 'admin-status--approved',
        REJECTED: 'admin-status--rejected',
    }
    if (canAdminRestore(item)) return 'admin-status--delisted'
    return classes[item.reviewStatus]
}

function statusIcon(item: AdminReviewListItemDTO): string {
    const icons: Record<AdminReviewListItemDTO['reviewStatus'], string> = {
        PENDING_REVIEW: 'mdi-shield-alert-outline',
        APPROVED: 'mdi-check-circle-outline',
        REJECTED: 'mdi-close-circle-outline',
    }
    if (canAdminRestore(item)) return 'mdi-delete-clock-outline'
    return icons[item.reviewStatus]
}

function canAdminDelist(item: AdminReviewListItemDTO): boolean {
    return item.status === 'PUBLISHED' && item.reviewStatus === 'APPROVED' && !item.deletedAt
}

function canAdminRestore(item: AdminReviewListItemDTO): boolean {
    return item.canRestore === true || (item.status === 'DELETED' && item.reviewStatus === 'APPROVED' && Boolean(item.deletedAt))
}

function creatorName(item: AdminReviewListItemDTO): string {
    const creator = item.creator as AdminReviewListItemDTO['creator'] | undefined
    return creator?.nickname ?? creator?.username ?? '未知创作者'
}

function formatDuration(ms: number): string {
    const totalSeconds = Math.max(0, Math.round(ms / 1000))
    const minutes = Math.floor(totalSeconds / 60)
    const seconds = totalSeconds % 60
    return `${String(minutes).padStart(2, '0')}:${String(seconds).padStart(2, '0')}`
}

function submitKeyword(): void {
    addAdminSearchHistory(keywordDraft.value)
    updateFilters({ keyword: keywordDraft.value, page: 1 })
}

function saveSearchHistory(): void {
    addAdminSearchHistory(keywordDraft.value)
}

function openReview(id: string | number): void {
    void router.push(`/admin/reviews/${String(id)}`)
}

function reviewCoverUrl(item: AdminReviewListItemDTO): string {
    return resolveFileUrl(item.coverUrl ?? item.primaryVideo.posterUrl ?? PLACEHOLDER_COVER)
}

function requestDelist(item: AdminReviewListItemDTO): void {
    delistDialog.tutorialId = item.id
    delistDialog.reason = ''
    delistDialog.show = true
}

function requestRestore(item: AdminReviewListItemDTO): void {
    restoreDialog.tutorialId = item.id
    restoreDialog.show = true
}

async function confirmDelist(): Promise<void> {
    if (delistDialog.tutorialId === null) return
    delistDialog.loading = true
    try {
        await adminReviewRepository.delistTutorial(delistDialog.tutorialId, delistDialog.reason)
        notification.color = 'success'
        notification.message = '教程已下架'
        notification.show = true
        delistDialog.show = false
        await load()
    } catch (error) {
        notification.color = 'error'
        notification.message = getApiErrorMessage(error, '下架教程失败，请稍后重试')
        notification.show = true
    } finally {
        delistDialog.loading = false
    }
}

async function confirmRestore(): Promise<void> {
    if (restoreDialog.tutorialId === null) return
    restoreDialog.loading = true
    try {
        await adminReviewRepository.restoreTutorial(restoreDialog.tutorialId)
        notification.color = 'success'
        notification.message = '教程已恢复上架'
        notification.show = true
        restoreDialog.show = false
        await load()
    } catch (error) {
        notification.color = 'error'
        notification.message = getApiErrorMessage(error, '恢复上架失败，请稍后重试')
        notification.show = true
    } finally {
        restoreDialog.loading = false
    }
}

function handleReviewCardKeydown(event: KeyboardEvent, id: string | number): void {
    if (event.key !== 'Enter' && event.key !== ' ') return
    event.preventDefault()
    openReview(id)
}
</script>

<template>
    <v-container class="admin-review-page" fluid>
        <section class="admin-header">
            <div>
                <h1>审核中心</h1>
                <p>审核创作者提交的视频教程内容，检查视频、教程信息与步骤结构</p>
            </div>
        </section>

        <div class="review-stats">
            <v-card v-for="card in statCards" :key="card.key" class="admin-stat-card" :class="card.className" variant="flat">
                <div>
                    <span>{{ card.label }}</span>
                    <strong>{{ overview?.[card.key] ?? 0 }}</strong>
                </div>
                <div class="admin-stat-icon">
                    <v-icon :icon="card.icon" size="30" />
                </div>
            </v-card>
        </div>

        <section class="admin-floating-toolbar">
            <div class="admin-floating-pills">
                <v-btn
                    v-for="tab in tabs"
                    :key="tab.value"
                    class="admin-filter-pill"
                    :class="{ 'admin-filter-pill--active': status === tab.value }"
                    :variant="status === tab.value ? 'flat' : 'text'"
                    @click="updateFilters({ view: tab.value, page: 1 })"
                >
                    {{ tab.label }}
                </v-btn>
            </div>
            <SearchHistoryCombobox
                v-model="keywordDraft"
                :items="adminSearchHistory"
                name="admin-reviews"
                class="admin-floating-search"
                prepend-inner-icon="mdi-magnify"
                placeholder="搜索教程标题、创作者..."
                hide-details
                density="compact"
                variant="solo"
                rounded
                clearable
                @submit="submitKeyword"
                @blur="saveSearchHistory"
                @clear-history="clearAdminSearchHistory"
                @remove-history="removeAdminSearchHistory"
            />
        </section>

        <v-alert v-if="error" type="error" variant="tonal" class="mb-4" :text="error"><template #append><v-btn variant="text" @click="load">重试</v-btn></template></v-alert>
        <div v-if="loading" class="admin-review-loading">
            <v-progress-linear
                color="primary"
                bg-color="surface-container"
                height="6"
                indeterminate
                rounded
                class="admin-review-loading-bar"
            />
        </div>

        <section v-else class="review-card-list">
            <v-empty-state v-if="page.items.length === 0" icon="mdi-file-search-outline" title="没有找到符合条件的审核记录" />
            <v-card
                v-for="item in page.items"
                v-else
                :key="item.id"
                class="review-course-card"
                variant="flat"
                role="link"
                tabindex="0"
                @click="openReview(item.id)"
                @keydown="handleReviewCardKeydown($event, item.id)"
            >
                <div class="review-cover">
                    <v-img cover :src="reviewCoverUrl(item)" />
                    <div class="review-duration">
                        <v-icon icon="mdi-play-circle-outline" size="13" />
                        {{ formatDuration(item.primaryVideo.durationMs) }}
                    </div>
                </div>

                <div class="review-course-main">
                    <h2>{{ item.title }}</h2>
                    <p>{{ item.summary ?? '暂无简介' }}</p>
                    <div class="review-meta">
                        <span>{{ creatorName(item) }}</span>
                        <i />
                        <span class="review-community">{{ item.community.name }}</span>
                        <i />
                        <span class="review-steps"><v-icon icon="mdi-layers-outline" size="15" /> 步骤结构</span>
                        <i />
                        <span>{{ item.submittedAt }} 提交</span>
                    </div>
                </div>

                <div class="review-card-actions">
                    <span class="admin-status-chip" :class="statusClass(item)">
                        <v-icon :icon="statusIcon(item)" size="16" />
                        {{ statusLabel(item) }}
                    </span>
                    <v-tooltip v-if="canAdminDelist(item)" text="下架教程" location="top">
                        <template #activator="{ props }">
                            <v-btn
                                v-bind="props"
                                class="review-action-icon review-action-icon--danger"
                                variant="outlined"
                                icon="mdi-delete-outline"
                                aria-label="下架教程"
                                @click.stop="requestDelist(item)"
                            />
                        </template>
                    </v-tooltip>
                    <v-tooltip v-if="canAdminRestore(item)" text="恢复上架" location="top">
                        <template #activator="{ props }">
                            <v-btn
                                v-bind="props"
                                class="review-action-icon"
                                variant="outlined"
                                icon="mdi-restore"
                                aria-label="恢复上架"
                                @click.stop="requestRestore(item)"
                            />
                        </template>
                    </v-tooltip>
                    <v-btn class="review-action-btn" variant="flat" @click.stop="openReview(item.id)">查看审核</v-btn>
                </div>
            </v-card>
        </section>

        <div v-if="!loading && page.total > page.size" class="admin-pagination">
            <AppPagination
                :page="currentPage"
                :total="page.total"
                :size="page.size"
                :disabled="loading"
                aria-label="审核中心分页"
                @update:page="updateFilters({ page: $event })"
            />
        </div>

        <v-dialog v-model="delistDialog.show" max-width="480">
            <v-card class="admin-confirm-dialog" variant="flat">
                <v-card-title>下架教程</v-card-title>
                <v-card-text>
                    <p>下架后，普通用户将无法访问该教程。</p>
                    <p>该操作不会移除视频、字幕、封面或 Markdown 文件。</p>
                    <v-textarea
                        v-model="delistDialog.reason"
                        class="mt-4"
                        label="下架原因（可选）"
                        variant="outlined"
                        rows="3"
                        auto-grow
                        hide-details
                    />
                </v-card-text>
                <v-card-actions>
                    <v-spacer />
                    <v-btn variant="text" :disabled="delistDialog.loading" @click="delistDialog.show = false">取消</v-btn>
                    <v-btn color="error" variant="flat" :loading="delistDialog.loading" @click="confirmDelist">确认下架</v-btn>
                </v-card-actions>
            </v-card>
        </v-dialog>

        <v-dialog v-model="restoreDialog.show" max-width="420">
            <v-card class="admin-confirm-dialog" variant="flat">
                <v-card-title>恢复上架</v-card-title>
                <v-card-text>
                    <p>恢复后，该教程将重新公开展示。</p>
                </v-card-text>
                <v-card-actions>
                    <v-spacer />
                    <v-btn variant="text" :disabled="restoreDialog.loading" @click="restoreDialog.show = false">取消</v-btn>
                    <v-btn color="primary" variant="flat" :loading="restoreDialog.loading" @click="confirmRestore">确认恢复</v-btn>
                </v-card-actions>
            </v-card>
        </v-dialog>

        <v-snackbar v-model="notification.show" :color="notification.color" location="top right">
            {{ notification.message }}
        </v-snackbar>
    </v-container>
</template>
