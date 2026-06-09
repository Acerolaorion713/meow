<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { creatorRepository } from '@/api/creator'
import CreatorListToolbar from '@/components/creator/CreatorListToolbar.vue'
import CreatorTutorialTable from '@/components/creator/CreatorTutorialTable.vue'
import { useCreatorTutorials } from '@/composables/creator'
import { getApiErrorMessage } from '@/utils/api'
import type { AuthoringStatusFilter } from '@/types/creator'
import '@/styles/creator.scss'

const router = useRouter()
const keywordDraft = ref('')
const { status, currentPage, page, loading, error, updateFilters, load } = useCreatorTutorials()
const notification = reactive({
    show: false,
    color: 'success',
    message: '',
})
const withdrawDialog = reactive({
    show: false,
    tutorialId: null as string | number | null,
    loading: false,
})

const statuses: { value: AuthoringStatusFilter; label: string }[] = [
    { value: 'ALL', label: '全部' },
    { value: 'DRAFT', label: '草稿' },
    { value: 'VIDEO_PROCESSING', label: '视频处理中' },
    { value: 'PENDING_REVIEW', label: '待审核' },
    { value: 'PUBLISHED', label: '已发布' },
    { value: 'REJECTED', label: '未通过' },
    { value: 'WITHDRAWN', label: '已撤回' },
]

function goEdit(id: string | number): void {
    void router.push(`/creator/${String(id)}/edit`)
}

function goPreview(id: string | number): void {
    void router.push(`/creator/${String(id)}/preview`)
}

function withdrawReview(id: string | number): void {
    withdrawDialog.tutorialId = id
    withdrawDialog.show = true
}

async function confirmWithdrawToDraft(): Promise<void> {
    if (withdrawDialog.tutorialId === null) return
    withdrawDialog.loading = true
    try {
        await creatorRepository.withdrawToDraft(withdrawDialog.tutorialId)
        notification.color = 'success'
        notification.message = '已撤回为草稿'
        notification.show = true
        withdrawDialog.show = false
        await load()
    } catch (error) {
        notification.color = 'error'
        notification.message = getApiErrorMessage(error, '当前暂时无法撤回，请稍后再试')
        notification.show = true
    } finally {
        withdrawDialog.loading = false
    }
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

        <CreatorListToolbar v-model:keyword-draft="keywordDraft" :status="status" :statuses="statuses" @filter="updateFilters" />

        <v-alert v-if="error" type="warning" variant="tonal" class="mb-4">
            <div class="d-flex align-center justify-space-between ga-4">
                <span>当前列表暂时无法完整刷新。</span>
                <v-btn variant="text" @click="load">重试</v-btn>
            </div>
        </v-alert>
        <div v-if="loading" class="creator-list-loading">
            <v-progress-linear
                color="primary"
                bg-color="surface-container"
                height="6"
                indeterminate
                rounded
                class="creator-list-loading-bar"
            />
        </div>

        <CreatorTutorialTable
            v-else
            :page="page"
            @edit="goEdit"
            @preview="goPreview"
            @withdraw="withdrawReview"
        />

        <div v-if="!loading && page.total > page.size" class="creator-pagination">
            <v-pagination
                :model-value="currentPage"
                :length="Math.ceil(page.total / page.size)"
                rounded="circle"
                @update:model-value="updateFilters({ page: $event })"
            />
        </div>

        <v-snackbar v-model="notification.show" :color="notification.color" location="top right">
            {{ notification.message }}
        </v-snackbar>

        <v-dialog v-model="withdrawDialog.show" max-width="460">
            <v-card class="creator-confirm-dialog" variant="flat">
                <v-card-title>撤回为草稿</v-card-title>
                <v-card-text>
                    <p>撤回后，该教程将回到草稿状态。</p>
                    <p>如果教程正在审核，管理员将不再看到该审核项。</p>
                    <p>如果教程已经发布，普通用户将无法继续访问。</p>
                    <p>后续需要重新提交审核。</p>
                </v-card-text>
                <v-card-actions>
                    <v-spacer />
                    <v-btn variant="text" :disabled="withdrawDialog.loading" @click="withdrawDialog.show = false">取消</v-btn>
                    <v-btn color="error" variant="flat" :loading="withdrawDialog.loading" @click="confirmWithdrawToDraft">确认撤回</v-btn>
                </v-card-actions>
            </v-card>
        </v-dialog>
    </v-container>
</template>
