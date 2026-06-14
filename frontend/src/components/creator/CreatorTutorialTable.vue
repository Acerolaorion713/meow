<script setup lang="ts">
import { computed, ref } from 'vue'
import type { PageResponse } from '@/types/api'
import type { AuthoringTutorialListItemDTO } from '@/types/creator'

const props = defineProps<{
    page: PageResponse<AuthoringTutorialListItemDTO>
}>()

const emit = defineEmits<{
    edit: [id: string | number]
    preview: [id: string | number]
    withdraw: [id: string | number]
    delete: [id: string | number]
}>()

function statusColor(item: AuthoringTutorialListItemDTO): string {
    if (item.primaryVideo?.status === 'PROCESSING') return 'info'
    if (item.reviewStatus === 'PENDING_REVIEW') return 'warning'
    if (item.status === 'PUBLISHED' || item.reviewStatus === 'APPROVED') return 'success'
    if (item.reviewStatus === 'REJECTED') return 'error'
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
    if (item.reviewStatus === 'PENDING_REVIEW') return labels.PENDING_REVIEW ?? '待审核'
    if (item.reviewStatus === 'REJECTED') return labels.REJECTED ?? '未通过'
    if (item.reviewStatus === 'WITHDRAWN') return labels.WITHDRAWN ?? '已撤回'
    return labels[item.status] ?? item.status
}

function canWithdraw(item: AuthoringTutorialListItemDTO): boolean {
    if (isAdminDelisted(item)) return false
    return (
        item.authorOwned !== false &&
        !item.deletedAt &&
        (item.reviewStatus === 'PENDING_REVIEW' || item.reviewStatus === 'REJECTED' || item.reviewStatus === 'APPROVED' || item.status === 'PUBLISHED')
    )
}

function canDeleteDraft(item: AuthoringTutorialListItemDTO): boolean {
    return item.authorOwned !== false && item.status === 'DRAFT' && ['DRAFT', 'WITHDRAWN', 'REJECTED'].includes(item.reviewStatus)
}

function isAdminDelisted(item: AuthoringTutorialListItemDTO): boolean {
    return item.status === 'DELETED' && item.reviewStatus === 'APPROVED' && Boolean(item.deletedAt)
}

function canEdit(item: AuthoringTutorialListItemDTO): boolean {
    if (isAdminDelisted(item)) return false
    return item.canEdit !== false && item.reviewStatus !== 'REJECTED'
}

function canPreview(item: AuthoringTutorialListItemDTO): boolean {
    return !isAdminDelisted(item)
}

const visibleItems = computed(() => props.page.items.filter((item) => !isAdminDelisted(item)))
const rejectReasonDialog = ref(false)
const selectedRejectItem = ref<AuthoringTutorialListItemDTO | null>(null)
const selectedRejectReason = computed(() => {
    const reason = selectedRejectItem.value?.rejectedReason?.trim() ?? ''
    return reason.length > 0 ? reason : '暂无驳回原因详情'
})

function editLabel(): string {
    return '继续编辑'
}

function canViewRejectReason(item: AuthoringTutorialListItemDTO): boolean {
    return item.reviewStatus === 'REJECTED'
}

function withdrawLabel(item: AuthoringTutorialListItemDTO): string {
    if (item.status === 'PUBLISHED' || item.reviewStatus === 'APPROVED') return '撤回为草稿'
    return item.reviewStatus === 'REJECTED' ? '撤回草稿' : '撤回审核'
}

function openRejectReason(item: AuthoringTutorialListItemDTO): void {
    selectedRejectItem.value = item
    rejectReasonDialog.value = true
}
</script>

<template>
    <v-card class="creator-table-card" variant="flat">
        <v-empty-state v-if="visibleItems.length === 0" icon="mdi-file-document-outline" title="暂无投稿" text="创建第一篇教程草稿后会显示在这里。" />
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
                    <tr v-for="item in visibleItems" :key="item.id">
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
                            <v-btn v-if="canEdit(item)" class="creator-action-btn creator-action-btn--edit" size="small" variant="flat" @click="emit('edit', item.id)">{{ editLabel() }}</v-btn>
                            <v-btn v-else-if="canWithdraw(item)" class="creator-action-btn creator-action-btn--warning" size="small" variant="flat" @click="emit('withdraw', item.id)">{{ withdrawLabel(item) }}</v-btn>
                            <v-tooltip v-if="canViewRejectReason(item)" text="查看驳回原因" location="top">
                                <template #activator="{ props: activatorProps }">
                                    <v-btn
                                        v-bind="activatorProps"
                                        class="creator-action-icon creator-action-icon--danger"
                                        size="small"
                                        variant="outlined"
                                        icon="mdi-alert-circle-outline"
                                        aria-label="查看驳回原因"
                                        @click="openRejectReason(item)"
                                    />
                                </template>
                            </v-tooltip>
                            <v-btn
                                v-if="canPreview(item)"
                                class="creator-action-icon creator-action-icon--muted"
                                size="small"
                                variant="outlined"
                                icon="mdi-eye-outline"
                                aria-label="预览"
                                @click="emit('preview', item.id)"
                            />
                            <v-tooltip v-if="false && canWithdraw(item) && item.reviewStatus !== 'REJECTED'" text="撤回审核" location="top">
                                <template #activator="{ props: activatorProps }">
                                    <v-btn
                                        v-bind="activatorProps"
                                        class="creator-action-icon creator-action-icon--danger"
                                        size="small"
                                        variant="outlined"
                                        icon="mdi-undo-variant"
                                        aria-label="撤回审核"
                                        @click="emit('withdraw', item.id)"
                                    />
                                </template>
                            </v-tooltip>
                            <v-tooltip v-if="canDeleteDraft(item)" text="删除草稿" location="top">
                                <template #activator="{ props: activatorProps }">
                                    <v-btn
                                        v-bind="activatorProps"
                                        class="creator-action-icon creator-action-icon--danger"
                                        size="small"
                                        variant="outlined"
                                        icon="mdi-delete-outline"
                                        aria-label="删除草稿"
                                        @click="emit('delete', item.id)"
                                    />
                                </template>
                            </v-tooltip>
                        </td>
                    </tr>
                </tbody>
            </table>
        </div>

        <v-dialog v-model="rejectReasonDialog" width="min(560px, calc(100vw - 32px))">
            <v-card class="creator-reject-dialog" variant="flat">
                <div class="creator-reject-dialog__head">
                    <div>
                        <h3>驳回原因</h3>
                        <p>{{ selectedRejectItem?.title }}</p>
                    </div>
                    <v-btn icon="mdi-close" variant="text" @click="rejectReasonDialog = false" />
                </div>
                <div class="creator-reject-dialog__body">
                    {{ selectedRejectReason }}
                </div>
                <div class="creator-reject-dialog__actions">
                    <v-btn color="primary" variant="flat" @click="rejectReasonDialog = false">知道了</v-btn>
                </div>
            </v-card>
        </v-dialog>
    </v-card>
</template>
