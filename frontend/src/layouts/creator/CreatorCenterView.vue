<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { creatorRepository } from '@/api/creator'
import CreatorListToolbar from '@/components/creator/CreatorListToolbar.vue'
import CreatorTutorialTable from '@/components/creator/CreatorTutorialTable.vue'
import { useCreatorTutorials } from '@/composables/creator'
import type { AuthoringListStatusFilter } from '@/types/creator'
import '@/styles/creator.scss'

const router = useRouter()
const keywordDraft = ref('')
const { status, currentPage, page, loading, error, updateFilters, load } = useCreatorTutorials()
const notification = reactive({
    show: false,
    color: 'success',
    message: '',
})

const statuses: { value: AuthoringListStatusFilter; label: string }[] = [
    { value: 'ALL', label: '全部' },
    { value: 'DRAFT', label: '草稿' },
    { value: 'PROCESSING', label: '视频处理中' },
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

async function withdrawReview(id: string | number): Promise<void> {
    try {
        await creatorRepository.withdrawReview(id)
        notification.color = 'success'
        notification.message = '已撤回审核'
        notification.show = true
        await load()
    } catch {
        notification.color = 'error'
        notification.message = '当前暂时无法撤回，请稍后再试'
        notification.show = true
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
        <v-skeleton-loader v-if="loading" type="table" />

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
    </v-container>
</template>
