<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import CanvasWorkspace from '@/components/canvas/CanvasWorkspace.vue'
import CreatorPreviewActions from '@/components/creator/CreatorPreviewActions.vue'
import CreatorSubmitSuccessDialog from '@/components/creator/CreatorSubmitSuccessDialog.vue'
import { creatorRepository } from '@/api/creator'
import { useCreatorPreviewCanvas } from '@/composables/creator'
import { useCreatorPreview } from '@/composables/creator'
import { canDeleteCreatorDraft, clearCreatorDraftStep, hasReadyCreatorVideo, hasValidCreatorBasicInfo, isCreatorWithdrawRequired, resolveCreatorStepRoute, writeCreatorDraftStep } from '@/utils/creatorFlow'
import { ApiRequestError } from '@/utils/api'
import type { AuthoringTutorialDetailDTO } from '@/types/creator'
import '@/styles/canvas.scss'
import '@/styles/creator.scss'

const { tutorialId, workspace, blockers, primaryErrorMessage, loading, submitted, load, submitReview } = useCreatorPreview()
const router = useRouter()
const successDialog = ref(false)
const detail = ref<AuthoringTutorialDetailDTO | null>(null)
const actionError = ref<string | null>(null)
const actionErrorVisible = ref(false)
const draftActionDialog = ref<'withdraw' | 'delete' | null>(null)
const draftActionLoading = ref(false)
let redirectTimer: number | null = null

const {
    canvasStore,
    activePage,
    tldrMode,
    tutorialHint,
    setActivePage,
    seekTutorialStep,
    backToCurrentPlaybackStep,
    layout,
    activePane,
    draggingNodeId,
    paneStates,
    hasWorkspace,
    handleDrop,
    handleResize,
    applyPreset,
    floatingBounds,
    hubPosition,
    openWidgetList,
    floatingPanes,
    toggleWidget,
    closePane,
    bringToFront,
    updateFloatingRect,
    unpinPane,
    pinPane,
    maximizePane,
} = useCreatorPreviewCanvas(workspace, tutorialId)

const withdrawRequired = computed(() => isCreatorWithdrawRequired(detail.value))
const withdrawRequiredMessage = computed(() => {
    if (detail.value?.reviewStatus === 'REJECTED') return '该投稿未通过审核，需先撤回草稿后才能继续编辑。'
    if (detail.value?.reviewStatus === 'PENDING_REVIEW') return '该投稿正在审核中，需先撤回草稿后才能继续编辑。'
    return '该作品已通过或已发布，需先撤回为草稿后才能继续编辑。'
})
const canDeleteDraft = computed(() => canDeleteCreatorDraft(detail.value))
const submitBlocked = computed(() => blockers.value.length > 0 || withdrawRequired.value)

function displayError(caught: unknown, fallback: string): string {
    return caught instanceof ApiRequestError || caught instanceof Error ? caught.message : fallback
}

async function handleSubmitReview(): Promise<void> {
    if (submitBlocked.value) {
        actionError.value = blockers.value[0] ?? withdrawRequiredMessage.value
        actionErrorVisible.value = true
        return
    }
    actionError.value = null
    try {
        const ok = await submitReview()
        if (!ok) {
            actionError.value = blockers.value[0] ?? '提交审核前还有需要处理的问题'
            actionErrorVisible.value = true
            return
        }
        successDialog.value = true
        if (redirectTimer) {
            window.clearTimeout(redirectTimer)
        }
        redirectTimer = window.setTimeout(() => {
            void router.push('/creator')
        }, 1200)
    } catch (caught) {
        actionError.value = displayError(caught, '提交审核失败，请检查教程结构后重试')
        actionErrorVisible.value = true
    }
}

async function confirmDraftAction(): Promise<void> {
    if (!draftActionDialog.value) return
    draftActionLoading.value = true
    actionError.value = null
    try {
        if (draftActionDialog.value === 'withdraw') {
            await creatorRepository.withdrawReview(tutorialId.value)
            clearCreatorDraftStep(tutorialId.value)
            draftActionDialog.value = null
            await router.replace(resolveCreatorStepRoute(tutorialId.value, 'UPLOAD'))
            return
        }
        await creatorRepository.deleteDraft(tutorialId.value)
        clearCreatorDraftStep(tutorialId.value)
        draftActionDialog.value = null
        await router.replace('/creator')
    } catch (caught) {
        actionError.value = displayError(caught, draftActionDialog.value === 'withdraw' ? '当前暂时无法撤回，请稍后再试' : '当前暂时无法删除草稿，请稍后再试')
        actionErrorVisible.value = true
    } finally {
        draftActionLoading.value = false
    }
}

onMounted(() => {
    void (async () => {
        try {
            detail.value = await creatorRepository.getTutorial(tutorialId.value)
            if (!hasValidCreatorBasicInfo(detail.value) || !hasReadyCreatorVideo(detail.value)) {
                await router.replace(resolveCreatorStepRoute(tutorialId.value, 'UPLOAD'))
                return
            }
            writeCreatorDraftStep(tutorialId.value, 'PREVIEW')
        } catch {
            // Keep the existing preview loader responsible for presenting load failures.
        }
        await load()
    })()
})

onBeforeUnmount(() => {
    if (redirectTimer) {
        window.clearTimeout(redirectTimer)
        redirectTimer = null
    }
})
</script>

<template>
    <div class="creator-preview-main">
        <div class="creator-preview-canvas-page">
            <v-alert v-if="blockers.length && workspace" type="warning" variant="tonal" class="creator-preview-alert">
                <div v-for="blocker in blockers" :key="blocker">{{ blocker }}</div>
            </v-alert>
            <v-alert v-if="withdrawRequired" type="warning" variant="tonal" class="creator-preview-alert">
                <div class="d-flex align-center justify-space-between ga-4">
                    <div>
                        <strong>{{ withdrawRequiredMessage }}</strong>
                        <div v-if="detail?.rejectedReason" class="mt-1">原因：{{ detail.rejectedReason }}</div>
                    </div>
                    <div class="d-flex ga-2">
                        <v-btn color="warning" variant="flat" @click="draftActionDialog = 'withdraw'">撤回草稿</v-btn>
                        <v-btn v-if="canDeleteDraft" color="error" variant="tonal" @click="draftActionDialog = 'delete'">删除草稿</v-btn>
                    </div>
                </div>
            </v-alert>
            <v-snackbar v-model="actionErrorVisible" color="error" location="top right" timeout="3600">
                {{ actionError }}
            </v-snackbar>
            <v-skeleton-loader v-if="loading" class="creator-preview-loader" type="article, article" />

            <v-card v-else-if="!workspace" class="creator-flow-card creator-preview-alert" variant="flat">
                <div class="d-flex flex-column ga-4">
                    <div>
                        <h2>预览暂不可用</h2>
                        <p class="text-medium-emphasis mt-2">{{ primaryErrorMessage ?? '预览信息加载失败，请稍后重试。' }}</p>
                    </div>
                    <v-alert v-if="blockers.length" type="warning" variant="tonal" density="compact">
                        <div v-for="blocker in blockers" :key="blocker">{{ blocker }}</div>
                    </v-alert>
                    <div class="d-flex ga-3">
                        <v-btn color="primary" variant="flat" @click="load">重试</v-btn>
                        <v-btn variant="text" @click="router.push(`/creator/${tutorialId}/edit`)">返回编辑</v-btn>
                    </div>
                </div>
            </v-card>

            <CanvasWorkspace
                v-else
                :error="canvasStore.error"
                :has-workspace="hasWorkspace"
                mode="preview"
                readonly
                disable-progress
                disable-interactions
                :layout="layout"
                :active-pane="activePane"
                :comments-open="openWidgetList.includes('comments')"
                :dragging-node-id="draggingNodeId"
                :player-pane="paneStates.player"
                :floating-panes="floatingPanes"
                :floating-bounds="floatingBounds"
                :open-widget-list="openWidgetList"
                :hub-position="hubPosition"
                :active-page="activePage"
                :tldr-mode="tldrMode"
                :tutorial-hint="tutorialHint"
                @focus="activePane = $event"
                @close="closePane"
                @unpin="unpinPane"
                @maximize="maximizePane"
                @drag-start="draggingNodeId = $event"
                @drag-end="draggingNodeId = null"
                @drop="handleDrop"
                @resize="handleResize"
                @pin="pinPane"
                @bring-to-front="bringToFront"
                @update-floating-rect="(key, rect) => updateFloatingRect(key, rect)"
                @update-hub-position="hubPosition = $event"
                @toggle-widget="toggleWidget"
                @preset="applyPreset"
                @update-active-page="setActivePage"
                @update-tldr-mode="tldrMode = $event"
                @seek-step="seekTutorialStep"
                @back-to-current-step="backToCurrentPlaybackStep"
            />

            <CreatorPreviewActions
                :tutorial-id="tutorialId"
                :blocked="submitBlocked"
                :submitted="submitted"
                @back="router.push(`/creator/${tutorialId}/edit`)"
                @submit="handleSubmitReview"
            />

            <CreatorSubmitSuccessDialog v-model="successDialog" />

            <v-dialog :model-value="draftActionDialog !== null" max-width="460" @update:model-value="(value) => { if (!value) draftActionDialog = null }">
                <v-card class="creator-confirm-dialog" variant="flat">
                    <v-card-title>{{ draftActionDialog === 'withdraw' ? '确认撤回这个未通过的投稿？' : '确认删除这个草稿？' }}</v-card-title>
                    <v-card-text>
                        <template v-if="draftActionDialog === 'withdraw'">
                            撤回后，该投稿将回到可编辑状态。你可以修改内容后重新提交审核。
                        </template>
                        <template v-else>
                            删除后，该投稿将从创作中心列表中移除。已上传的视频、封面、Markdown 和字幕将不再作为该投稿内容使用。
                        </template>
                    </v-card-text>
                    <v-card-actions>
                        <v-spacer />
                        <v-btn variant="text" :disabled="draftActionLoading" @click="draftActionDialog = null">取消</v-btn>
                        <v-btn color="error" variant="flat" :loading="draftActionLoading" @click="confirmDraftAction">{{ draftActionDialog === 'withdraw' ? '确认撤回' : '确认删除' }}</v-btn>
                    </v-card-actions>
                </v-card>
            </v-dialog>
        </div>
    </div>
</template>

<style scoped>
.creator-preview-main {
    overflow: hidden;
    min-height: 0;
}
</style>
