<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import type { ProfileSubmissionItemViewModel } from '@/types/profile'

defineProps<{
    submissions: ProfileSubmissionItemViewModel[]
    loading: boolean
    error: string | null
    page: number
    pageCount: number
}>()

const emit = defineEmits<{
    reload: []
    updatePage: [page: number]
}>()

const router = useRouter()
const rejectReasonDialog = ref(false)
const selectedRejectReason = ref('')

function goCreator(): void {
    void router.push('/creator')
}

function goCreate(): void {
    void router.push('/creator/new')
}

function goEdit(id: number): void {
    void router.push(`/creator/${String(id)}/edit`)
}

function goPreview(id: number): void {
    void router.push(`/creator/${String(id)}/preview`)
}

function goPublic(id: number): void {
    void router.push(`/canvas/${String(id)}`)
}

function openRejectReason(reason: string): void {
    selectedRejectReason.value = reason
    rejectReasonDialog.value = true
}

function isPublished(submission: ProfileSubmissionItemViewModel): boolean {
    return submission.status === 'PUBLISHED' && submission.reviewStatus === 'APPROVED'
}
</script>

<template>
    <div class="submission-stack">
        <div class="submission-top-actions">
            <v-btn
                variant="outlined"
                color="on-surface"
                prepend-icon="mdi-login-variant"
                class="submission-toolbar-button"
                @click="goCreator"
            >
                进入创作中心
            </v-btn>
            <v-btn
                color="primary"
                prepend-icon="mdi-plus"
                class="submission-toolbar-button submission-toolbar-button--primary"
                @click="goCreate"
            >
                创建新教程
            </v-btn>
        </div>

        <v-alert v-if="error" type="error" variant="tonal">
            <div class="d-flex align-center justify-space-between ga-4">
                <span>{{ error }}</span>
                <v-btn variant="text" color="error" @click="emit('reload')">重试</v-btn>
            </div>
        </v-alert>

        <v-skeleton-loader v-if="loading" type="list-item-avatar-three-line@3" />

        <v-card v-else-if="!submissions.length" class="profile-empty-state pa-10" variant="flat">
            <v-icon icon="mdi-cloud-upload-outline" size="42" />
            <p>暂无投稿</p>
        </v-card>

        <template v-else>
            <v-card
                v-for="submission in submissions"
                :key="submission.id"
                class="submission-item-card pa-4 pa-sm-5"
                variant="flat"
            >
                <v-img :src="submission.coverUrl || undefined" cover class="submission-cover" />
                <div class="submission-body">
                    <div class="submission-title-row">
                        <h3>{{ submission.title }}</h3>
                        <v-chip size="small" :color="submission.statusColor" variant="tonal" class="submission-status-chip">
                            {{ submission.statusText }}
                        </v-chip>
                    </div>
                    <p>{{ submission.summary }}</p>

                    <v-btn
                        v-if="submission.rejectedReason"
                        variant="tonal"
                        color="error"
                        density="comfortable"
                        prepend-icon="mdi-alert-circle-outline"
                        class="submission-reject"
                        @click="openRejectReason(submission.rejectedReason)"
                    >
                        查看驳回原因
                    </v-btn>

                    <div class="profile-meta">
                        <span>{{ submission.communityName }}</span>
                        <span>审核：{{ submission.reviewStatusText }}</span>
                        <span>主视频：{{ submission.primaryVideoText }}</span>
                        <span>创建：{{ submission.createdAtText }}</span>
                        <span>最后更新：{{ submission.updatedAtText }}</span>
                        <span v-if="submission.publishedAtText !== '-'">发布：{{ submission.publishedAtText }}</span>
                    </div>
                </div>
                <div class="submission-actions">
                    <v-btn
                        v-if="isPublished(submission)"
                        variant="tonal"
                        color="primary"
                        prepend-icon="mdi-eye-outline"
                        class="submission-preview-button"
                        @click="goPublic(submission.id)"
                    >
                        查看教程
                    </v-btn>
                    <v-btn color="on-surface" variant="text" class="submission-edit-button" @click="goEdit(submission.id)">
                        {{ isPublished(submission) ? '编辑并重新审核' : '继续编辑' }}
                    </v-btn>
                    <v-btn
                        v-if="!isPublished(submission)"
                        variant="tonal"
                        color="primary"
                        prepend-icon="mdi-eye-outline"
                        class="submission-preview-button"
                        @click="goPreview(submission.id)"
                    >
                        查看预览
                    </v-btn>
                </div>
            </v-card>
        </template>

        <div v-if="pageCount > 1" class="profile-list-pagination">
            <v-pagination
                :model-value="page"
                :length="pageCount"
                rounded="circle"
                @update:model-value="emit('updatePage', $event)"
            />
        </div>

        <v-dialog v-model="rejectReasonDialog" max-width="520">
            <v-card class="pa-4" variant="flat">
                <v-card-title class="px-0">驳回原因</v-card-title>
                <v-card-text class="px-0 text-body-2 submission-reject-dialog">
                    {{ selectedRejectReason }}
                </v-card-text>
                <v-card-actions class="px-0">
                    <v-spacer />
                    <v-btn color="primary" variant="flat" @click="rejectReasonDialog = false">知道了</v-btn>
                </v-card-actions>
            </v-card>
        </v-dialog>
    </div>
</template>
