<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { getCommunityPageApi } from '@/api/community'
import { creatorRepository } from '@/api/creator'
import AppPagination from '@/components/common/AppPagination.vue'
import CreatorListToolbar from '@/components/creator/CreatorListToolbar.vue'
import CreatorTutorialTable from '@/components/creator/CreatorTutorialTable.vue'
import { useCreatorTutorials } from '@/composables/creator'
import { getApiErrorMessage } from '@/utils/api'
import {
    clearCreatorDraftStep,
    canDeleteCreatorDraft,
    canWithdrawCreatorToDraft,
    readCreatorDraftStep,
    resolveCreatorDraftEntryStep,
    resolveCreatorStepRoute,
    TEMP_CREATOR_SUMMARY,
    TEMP_CREATOR_TITLE,
    writeCreatorDraftStep,
} from '@/utils/creatorFlow'
import type { AuthoringStatusFilter } from '@/types/creator'
import type { CreatorStatusLike } from '@/utils/creatorFlow'
import '@/styles/creator.scss'

const router = useRouter()
const keywordDraft = ref('')
const { status, currentPage, page, loading, error, updateFilters, load } = useCreatorTutorials()
const notification = reactive({
    show: false,
    color: 'success',
    message: '',
})
const creating = ref(false)
const continuingId = ref<string | number | null>(null)
const withdrawDialog = reactive({
    show: false,
    tutorialId: null as string | number | null,
    loading: false,
    kind: 'pending' as 'pending' | 'rejected' | 'published',
})
const deleteDialog = reactive({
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

const WITHDRAW_STATUS_MESSAGE = '当前投稿状态不允许撤回，请刷新后重试。'
const DELETE_STATUS_MESSAGE = '只有草稿可以删除，请先撤回为草稿。'

function notifyError(message: string): void {
    notification.color = 'error'
    notification.message = message
    notification.show = true
}

async function createSubmission(): Promise<void> {
    if (creating.value) return
    creating.value = true
    try {
        const communityPage = await getCommunityPageApi({ view: 'ALL', page: 1, size: 1 })
        const communityId = communityPage.items[0]?.id
        if (communityId == null) {
            notifyError('暂时没有可投稿的社区')
            return
        }
        const tutorial = await creatorRepository.createTutorial({
            title: TEMP_CREATOR_TITLE,
            summary: TEMP_CREATOR_SUMMARY,
            communityId,
        })
        writeCreatorDraftStep(tutorial.id, 'UPLOAD')
        await router.push(resolveCreatorStepRoute(tutorial.id, 'UPLOAD'))
    } catch (caught) {
        notifyError(getApiErrorMessage(caught, '新建投稿失败，请稍后再试'))
    } finally {
        creating.value = false
    }
}

async function goEdit(id: string | number): Promise<void> {
    continuingId.value = id
    try {
        const detail = await creatorRepository.getTutorial(id)
        const step = resolveCreatorDraftEntryStep(detail, readCreatorDraftStep(id))
        if (step === 'WITHDRAW_REQUIRED') {
            openWithdrawDialog(id, detail)
            return
        }
        await router.push(resolveCreatorStepRoute(id, step))
    } catch (caught) {
        notifyError(getApiErrorMessage(caught, '暂时无法打开该投稿，请稍后再试'))
    } finally {
        continuingId.value = null
    }
}

function goPreview(id: string | number): void {
    void router.push(`/creator/${String(id)}/preview`)
}

function findListItem(id: string | number) {
    return page.value.items.find((item) => String(item.id) === String(id))
}

function openWithdrawDialog(id: string | number, item: CreatorStatusLike): void {
    if (!canWithdrawCreatorToDraft(item)) {
        notifyError(WITHDRAW_STATUS_MESSAGE)
        return
    }
    withdrawDialog.tutorialId = id
    withdrawDialog.kind = item.reviewStatus === 'REJECTED'
        ? 'rejected'
        : item.status === 'PUBLISHED' && item.reviewStatus === 'APPROVED'
          ? 'published'
          : 'pending'
    withdrawDialog.show = true
}

async function withdrawReview(id: string | number): Promise<void> {
    const item = page.value.items.find((item) => String(item.id) === String(id))
    if (item) {
        openWithdrawDialog(id, item)
        return
    }
    try {
        const detail = await creatorRepository.getTutorial(id)
        openWithdrawDialog(id, detail)
    } catch (caught) {
        notifyError(getApiErrorMessage(caught, '暂时无法打开该投稿，请稍后再试'))
    }
}

function openDeleteDialog(id: string | number, item: CreatorStatusLike): void {
    if (!canDeleteCreatorDraft(item)) {
        notifyError(DELETE_STATUS_MESSAGE)
        return
    }
    deleteDialog.tutorialId = id
    deleteDialog.show = true
}

async function deleteDraft(id: string | number): Promise<void> {
    const item = findListItem(id)
    if (item) {
        openDeleteDialog(id, item)
        return
    }
    try {
        const detail = await creatorRepository.getTutorial(id)
        openDeleteDialog(id, detail)
    } catch (caught) {
        notifyError(getApiErrorMessage(caught, '暂时无法打开该投稿，请稍后再试'))
    }
}

async function confirmWithdrawToDraft(): Promise<void> {
    if (withdrawDialog.tutorialId === null) return
    withdrawDialog.loading = true
    try {
        const detail = await creatorRepository.getTutorial(withdrawDialog.tutorialId)
        if (!canWithdrawCreatorToDraft(detail)) {
            notifyError(WITHDRAW_STATUS_MESSAGE)
            withdrawDialog.show = false
            await load()
            return
        }
        await creatorRepository.withdrawReview(withdrawDialog.tutorialId)
        clearCreatorDraftStep(withdrawDialog.tutorialId)
        notification.color = 'success'
        notification.message = '已撤回为草稿，可以继续编辑。'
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

async function confirmDeleteDraft(): Promise<void> {
    if (deleteDialog.tutorialId === null) return
    deleteDialog.loading = true
    try {
        const detail = await creatorRepository.getTutorial(deleteDialog.tutorialId)
        if (!canDeleteCreatorDraft(detail)) {
            notifyError(DELETE_STATUS_MESSAGE)
            deleteDialog.show = false
            await load()
            return
        }
        await creatorRepository.deleteDraft(deleteDialog.tutorialId)
        clearCreatorDraftStep(deleteDialog.tutorialId)
        notification.color = 'success'
        notification.message = '草稿已删除。'
        notification.show = true
        deleteDialog.show = false
        await load()
    } catch (error) {
        notification.color = 'error'
        notification.message = getApiErrorMessage(error, '当前暂时无法删除草稿，请稍后再试')
        notification.show = true
    } finally {
        deleteDialog.loading = false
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
            <v-btn color="primary" class="creator-primary-btn" prepend-icon="mdi-plus" :loading="creating" @click="createSubmission">新建投稿</v-btn>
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
            @delete="deleteDraft"
        />

        <div v-if="!loading && page.total > page.size" class="creator-pagination">
            <AppPagination
                :page="currentPage"
                :total="page.total"
                :size="page.size"
                :disabled="loading"
                aria-label="创作中心分页"
                @update:page="updateFilters({ page: $event })"
            />
        </div>

        <v-snackbar v-model="notification.show" :color="notification.color" location="top right">
            {{ notification.message }}
        </v-snackbar>

        <v-dialog v-model="withdrawDialog.show" max-width="460">
            <v-card class="creator-confirm-dialog" variant="flat">
                <v-card-title>
                    {{
                        withdrawDialog.kind === 'published'
                            ? '确认撤回已发布作品？'
                            : withdrawDialog.kind === 'rejected'
                              ? '确认撤回这个未通过的投稿？'
                              : '确认撤回审核？'
                    }}
                </v-card-title>
                <v-card-text>
                    <template v-if="withdrawDialog.kind === 'published'">
                        <p>撤回后，该作品将从公开页面下线，并回到草稿状态。你需要修改后重新提交审核。</p>
                    </template>
                    <template v-else-if="withdrawDialog.kind === 'rejected'">
                        <p>撤回后，该投稿将回到可编辑草稿状态，你可以修改内容后重新提交审核。</p>
                    </template>
                    <template v-else>
                        <p>撤回后，该投稿将回到草稿状态，你可以继续修改后重新提交审核。</p>
                    </template>
                </v-card-text>
                <v-card-actions>
                    <v-spacer />
                    <v-btn variant="text" :disabled="withdrawDialog.loading" @click="withdrawDialog.show = false">取消</v-btn>
                    <v-btn color="error" variant="flat" :loading="withdrawDialog.loading" @click="confirmWithdrawToDraft">确认撤回</v-btn>
                </v-card-actions>
            </v-card>
        </v-dialog>

        <v-dialog v-model="deleteDialog.show" max-width="460">
            <v-card class="creator-confirm-dialog" variant="flat">
                <v-card-title>确认删除这个草稿？</v-card-title>
                <v-card-text>
                    <p>删除后，该投稿将从创作中心列表中移除。</p>
                    <p>已上传的视频、封面、Markdown 和字幕将不再作为该投稿内容使用。</p>
                </v-card-text>
                <v-card-actions>
                    <v-spacer />
                    <v-btn variant="text" :disabled="deleteDialog.loading" @click="deleteDialog.show = false">取消</v-btn>
                    <v-btn color="error" variant="flat" :loading="deleteDialog.loading" @click="confirmDeleteDraft">确认删除</v-btn>
                </v-card-actions>
            </v-card>
        </v-dialog>
    </v-container>
</template>
