<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { useCreatorTutorials } from '@/composables/useCreatorTutorials'
import type { AuthoringListStatusFilter, AuthoringTutorialListItemDTO } from '@/types/creator'
import '@/styles/creator.scss'

const router = useRouter()
const keywordDraft = ref('')
const { status, page, loading, error, updateFilters, load } = useCreatorTutorials()

const statuses: { value: AuthoringListStatusFilter; label: string }[] = [
    { value: 'ALL', label: '全部' },
    { value: 'DRAFT', label: '草稿' },
    { value: 'PROCESSING', label: '视频处理中' },
    { value: 'PENDING_REVIEW', label: '待审核' },
    { value: 'PUBLISHED', label: '已发布' },
    { value: 'REJECTED', label: '未通过' },
    { value: 'WITHDRAWN', label: '已撤回' },
]

function statusColor(item: AuthoringTutorialListItemDTO): string {
    if (item.primaryVideo?.status === 'PROCESSING') return 'info'
    if (item.status === 'PENDING_REVIEW') return 'warning'
    if (item.status === 'PUBLISHED' || item.status === 'APPROVED') return 'success'
    if (item.status === 'REJECTED') return 'error'
    return 'default'
}

function statusLabel(item: AuthoringTutorialListItemDTO): string {
    if (item.primaryVideo?.status === 'PROCESSING') return '视频处理中'
    const labels: Record<string, string> = {
        DRAFT: '草稿',
        PENDING_REVIEW: '待审核',
        APPROVED: '已发布',
        PUBLISHED: '已发布',
        REJECTED: '未通过',
        WITHDRAWN: '已撤回',
        ARCHIVED: '已归档',
    }
    return labels[item.status] ?? item.status
}

function canWithdraw(item: AuthoringTutorialListItemDTO): boolean {
    return item.status === 'PENDING_REVIEW' || item.primaryVideo?.status === 'PROCESSING'
}
</script>

<template>
    <v-container class="creator-page creator-page--wide" fluid>
        <section class="creator-header creator-header--plain">
            <div>
                <h1 class="text-h4 font-weight-bold">创作中心</h1>
                <p class="meow-muted mt-1">管理您的所有视频教程投稿</p>
            </div>
            <v-btn color="primary" class="creator-primary-btn" prepend-icon="mdi-plus" @click="router.push('/creator/new')">新建投稿</v-btn>
        </section>

        <section class="creator-floating-toolbar">
            <div class="creator-floating-pills">
                <v-btn
                    v-for="item in statuses"
                    :key="item.value"
                    class="creator-filter-pill"
                    :class="{ 'creator-filter-pill--active': status === item.value }"
                    :variant="status === item.value ? 'flat' : 'text'"
                    @click="updateFilters({ status: item.value, page: 1 })"
                >
                    {{ item.label }}
                </v-btn>
            </div>
            <v-text-field
                v-model="keywordDraft"
                class="creator-floating-search"
                prepend-inner-icon="mdi-magnify"
                placeholder="搜索投稿"
                hide-details
                density="compact"
                variant="solo"
                rounded
                @keyup.enter="updateFilters({ keyword: keywordDraft, page: 1 })"
            />
        </section>

        <v-alert v-if="error" type="error" variant="tonal" class="mb-4" :text="error"><template #append><v-btn variant="text" @click="load">重试</v-btn></template></v-alert>
        <v-skeleton-loader v-if="loading" type="table" />

        <v-card v-else class="creator-table-card" variant="flat">
            <v-empty-state v-if="page.total === 0" icon="mdi-file-document-outline" title="暂无投稿" text="创建第一篇教程草稿后会显示在这里。" />
            <div v-else class="creator-table-wrap">
                <table class="creator-table">
                    <thead>
                        <tr>
                            <th>教程信息</th>
                            <th>状态</th>
                            <th>内容情况</th>
                            <th class="text-right">操作</th>
                        </tr>
                    </thead>
                    <tbody>
                        <tr v-for="item in page.items" :key="item.id">
                            <td>
                                <div class="creator-course-cell">
                                    <div class="creator-course-icon"><v-icon icon="mdi-video-outline" size="18" /></div>
                                    <div>
                                        <div class="creator-course-title">
                                            <span>{{ item.title }}</span>
                                            <v-chip size="x-small" variant="tonal">{{ item.community.name }}</v-chip>
                                        </div>
                                        <p>{{ item.summary }}</p>
                                        <small>更新于 {{ item.updatedAt }}</small>
                                    </div>
                                </div>
                            </td>
                            <td><v-chip size="small" :color="statusColor(item)" variant="tonal" class="creator-status-chip">{{ statusLabel(item) }}</v-chip></td>
                            <td>
                                <div class="creator-asset-chips">
                                    <v-chip size="x-small" color="primary" variant="tonal" prepend-icon="mdi-video-outline">视频</v-chip>
                                    <v-chip size="x-small" :color="item.hasSource ? 'success' : undefined" variant="tonal" prepend-icon="mdi-file-document-outline">MD</v-chip>
                                    <v-chip size="x-small" :color="item.hasSubtitle ? 'purple' : undefined" variant="tonal" prepend-icon="mdi-subtitles-outline">字幕</v-chip>
                                    <v-chip size="x-small" :color="item.coverUrl ? 'deep-orange' : undefined" variant="tonal" prepend-icon="mdi-image-outline">封面</v-chip>
                                </div>
                            </td>
                            <td class="creator-row-actions">
                                <v-btn class="creator-action-btn creator-action-btn--edit" size="small" variant="flat" @click="router.push(`/creator/${item.id}/edit`)">继续编辑</v-btn>
                                <v-btn
                                    class="creator-action-icon creator-action-icon--muted"
                                    size="small"
                                    variant="outlined"
                                    icon="mdi-eye-outline"
                                    aria-label="预览"
                                    @click="router.push(`/creator/${item.id}/preview`)"
                                />
                                <v-btn
                                    v-if="item.status === 'DRAFT'"
                                    class="creator-action-icon creator-action-icon--muted"
                                    size="small"
                                    variant="outlined"
                                    icon="mdi-delete-outline"
                                    aria-label="删除"
                                />
                                <v-btn
                                    v-if="canWithdraw(item)"
                                    class="creator-action-btn creator-action-btn--warning"
                                    size="small"
                                    variant="outlined"
                                    prepend-icon="mdi-undo-variant"
                                >
                                    撤回审核
                                </v-btn>
                                <v-btn
                                    v-if="item.status === 'REJECTED'"
                                    class="creator-action-btn creator-action-btn--danger"
                                    size="small"
                                    variant="outlined"
                                    prepend-icon="mdi-information-outline"
                                >
                                    查看原因
                                </v-btn>
                            </td>
                        </tr>
                    </tbody>
                </table>
            </div>
        </v-card>
    </v-container>
</template>
