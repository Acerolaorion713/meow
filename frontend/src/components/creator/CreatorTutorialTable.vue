<script setup lang="ts">
import type { PageResponse } from '@/types/api'
import type { AuthoringTutorialListItemDTO } from '@/types/creator'

defineProps<{
    page: PageResponse<AuthoringTutorialListItemDTO>
}>()

const emit = defineEmits<{
    edit: [id: string | number]
    preview: [id: string | number]
}>()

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
    <v-card class="creator-table-card" variant="flat">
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
                            <v-btn class="creator-action-btn creator-action-btn--edit" size="small" variant="flat" @click="emit('edit', item.id)">继续编辑</v-btn>
                            <v-btn
                                class="creator-action-icon creator-action-icon--muted"
                                size="small"
                                variant="outlined"
                                icon="mdi-eye-outline"
                                aria-label="预览"
                                @click="emit('preview', item.id)"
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
</template>
