<script setup lang="ts">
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

                    <v-alert
                        v-if="submission.rejectedReason"
                        type="error"
                        variant="tonal"
                        density="compact"
                        class="submission-reject"
                    >
                        {{ submission.rejectedReason }}
                    </v-alert>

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
    </div>
</template>
