<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { useAdminReviews } from '@/composables/admin'
import type { AdminReviewListItemDTO, AdminReviewStatusFilter } from '@/types/adminReview'
import { PLACEHOLDER_COVER } from '@/config/assets'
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
const tabs: { value: AdminReviewStatusFilter; label: string }[] = [
    { value: 'ALL', label: '全部' },
    { value: 'PENDING_REVIEW', label: '未审核' },
    { value: 'APPROVED', label: '已通过' },
    { value: 'REJECTED', label: '未通过' },
]

const statCards = [
    { key: 'pendingCount', label: '未审核', icon: 'mdi-shield-alert-outline', className: 'admin-stat--pending' },
    { key: 'approvedCount', label: '已通过', icon: 'mdi-check-circle-outline', className: 'admin-stat--approved' },
    { key: 'rejectedCount', label: '未通过', icon: 'mdi-close-circle-outline', className: 'admin-stat--rejected' },
] as const

function statusLabel(item: AdminReviewListItemDTO): string {
    const labels: Record<AdminReviewListItemDTO['reviewStatus'], string> = {
        PENDING_REVIEW: '未审核',
        APPROVED: '已通过',
        REJECTED: '未通过',
    }
    return labels[item.reviewStatus]
}

function statusClass(item: AdminReviewListItemDTO): string {
    const classes: Record<AdminReviewListItemDTO['reviewStatus'], string> = {
        PENDING_REVIEW: 'admin-status--pending',
        APPROVED: 'admin-status--approved',
        REJECTED: 'admin-status--rejected',
    }
    return classes[item.reviewStatus]
}

function statusIcon(item: AdminReviewListItemDTO): string {
    const icons: Record<AdminReviewListItemDTO['reviewStatus'], string> = {
        PENDING_REVIEW: 'mdi-shield-alert-outline',
        APPROVED: 'mdi-check-circle-outline',
        REJECTED: 'mdi-close-circle-outline',
    }
    return icons[item.reviewStatus]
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
                    @click="updateFilters({ status: tab.value, page: 1 })"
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
                    <v-img cover :src="item.coverUrl ?? PLACEHOLDER_COVER" />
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
                    <v-btn class="review-action-btn" variant="flat" @click.stop="openReview(item.id)">查看审核</v-btn>
                </div>
            </v-card>
        </section>

        <div v-if="!loading && page.total > page.size" class="admin-pagination">
            <v-pagination
                :model-value="currentPage"
                :length="Math.ceil(page.total / page.size)"
                rounded="circle"
                @update:model-value="updateFilters({ page: $event })"
            />
        </div>
    </v-container>
</template>
