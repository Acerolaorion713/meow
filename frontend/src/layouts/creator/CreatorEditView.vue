<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { creatorRepository } from '@/api/creator'
import CreatorEditorToolbar from '@/components/creator/CreatorEditorToolbar.vue'
import CreatorMarkdownEditor from '@/components/creator/CreatorMarkdownEditor.vue'
import CreatorMarkdownPreview from '@/components/creator/CreatorMarkdownPreview.vue'
import CreatorTimestampEditor from '@/components/creator/CreatorTimestampEditor.vue'
import CreatorValidationPanel from '@/components/creator/CreatorValidationPanel.vue'
import CreatorVideoPanel from '@/components/creator/CreatorVideoPanel.vue'
import { ensureDefaultMarkdownSource, useCreatorEditor, useCreatorTimestamp } from '@/composables/creator'
import { ApiRequestError } from '@/utils/api'
import { canDeleteCreatorDraft, clearCreatorDraftStep, isCreatorEditableDraft, isCreatorWithdrawRequired, resolveCreatorDraftEntryStep, resolveCreatorStepRoute, writeCreatorDraftStep } from '@/utils/creatorFlow'
import '@/styles/creator.scss'

type EditorMode = 'source' | 'preview' | 'split'

const { tutorialId, detail, source, validation, loading, saving, error, autoDraftMessage, autoDraftSaveFailed, load, save } = useCreatorEditor()
const router = useRouter()
const activePage = ref(1)
const currentTime = ref(0)
const pendingSeekMs = ref<number | null>(null)
const editorMode = ref<EditorMode>('preview')
const tldrMode = ref(false)
const dirty = ref(false)
const actionError = ref<string | null>(null)
const playerRef = ref<{ seekToMs: (ms: number) => void; play: () => void } | null>(null)
const draftActionDialog = ref<'withdraw' | 'delete' | null>(null)
const draftActionLoading = ref(false)
let loadedOnce = false

const timestamp = useCreatorTimestamp({ source, activePage, currentTime })
const currentStep = timestamp.currentStep
const videoStatus = computed(() => detail.value?.primaryVideo?.status ?? 'EMPTY')
const canContinue = computed(() => canEnterEditMode.value && videoStatus.value === 'READY' && Boolean(detail.value?.primaryVideo?.playbackUrl))
const withdrawRequired = computed(() => isCreatorWithdrawRequired(detail.value))
const withdrawRequiredMessage = computed(() => {
    if (detail.value?.reviewStatus === 'REJECTED') return '该投稿未通过审核，需先撤回草稿后才能继续编辑。'
    if (detail.value?.reviewStatus === 'PENDING_REVIEW') return '该投稿正在审核中，需先撤回草稿后才能继续编辑。'
    return '该作品已通过或已发布，需先撤回为草稿后才能继续编辑。'
})
const canEnterEditMode = computed(() => !detail.value || isCreatorEditableDraft(detail.value))
const canDeleteDraft = computed(() => canDeleteCreatorDraft(detail.value))

function displayError(caught: unknown, fallback: string): string {
    return caught instanceof ApiRequestError || caught instanceof Error ? caught.message : fallback
}

function playAt(msText: string): void {
    const ms = timestamp.parseTimestampToMs(msText)
    pendingSeekMs.value = ms
    playerRef.value?.seekToMs(ms)
    playerRef.value?.play()
}

function seekPreviewStep(step: { timeStartMs: number | null }): void {
    if (typeof step.timeStartMs !== 'number') return
    pendingSeekMs.value = step.timeStartMs
    playerRef.value?.seekToMs(step.timeStartMs)
    playerRef.value?.play()
}

function backToCurrentPlaybackStep(): void {
    activePage.value = timestamp.findPlaybackStep()
}

async function saveDraft(): Promise<void> {
    actionError.value = null
    try {
        await save()
        dirty.value = false
    } catch (caught) {
        actionError.value = displayError(caught, '草稿保存失败，请稍后重试')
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
    } finally {
        draftActionLoading.value = false
    }
}

function backToUpload(): void {
    writeCreatorDraftStep(tutorialId.value, 'UPLOAD')
    void router.push(resolveCreatorStepRoute(tutorialId.value, 'UPLOAD'))
}

async function goPreview(): Promise<void> {
    if (dirty.value) {
        await saveDraft()
        if (actionError.value) return
    }
    try {
        detail.value = await ensureDefaultMarkdownSource(tutorialId.value, detail.value)
    } catch (caught) {
        actionError.value = displayError(caught, '默认文本草稿创建失败，请稍后重试')
        return
    }
    writeCreatorDraftStep(tutorialId.value, 'PREVIEW')
    await router.push(resolveCreatorStepRoute(tutorialId.value, 'PREVIEW'))
}

function setStepTime(kind: 'start' | 'end'): void {
    timestamp.replaceStepTime(kind)
    dirty.value = true
}

watch(source, () => {
    if (loadedOnce) dirty.value = true
})

onMounted(async () => {
    await load()
    if (autoDraftSaveFailed.value) dirty.value = true
    const entryStep = resolveCreatorDraftEntryStep(detail.value, 'EDIT')
    if (entryStep === 'UPLOAD' || entryStep === 'READONLY' || entryStep === 'PUBLIC_VIEW') {
        await router.replace(resolveCreatorStepRoute(tutorialId.value, entryStep))
        return
    }
    if (entryStep === 'WITHDRAW_REQUIRED') return
    writeCreatorDraftStep(tutorialId.value, 'EDIT')
    loadedOnce = true
})
</script>

<template>
    <v-container class="creator-page creator-editor-page" fluid>
        <v-alert v-if="error" type="error" variant="tonal" class="mb-3" :text="error" />
        <v-alert v-if="autoDraftMessage" type="success" variant="tonal" class="mb-3" :text="autoDraftMessage" />
        <v-alert v-if="withdrawRequired" type="warning" variant="tonal" class="mb-3">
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
        <v-alert v-else-if="detail && !canEnterEditMode" type="warning" variant="tonal" class="mb-3">
            当前状态不可编辑：{{ detail.status }} / {{ detail.reviewStatus }}
        </v-alert>
        <v-alert v-if="actionError" type="error" variant="tonal" class="mb-3" :text="actionError" />
        <v-skeleton-loader v-if="loading" type="article, article" />

        <section v-else-if="!withdrawRequired" class="creator-editor-grid">
            <div class="creator-editor-left">
                <CreatorVideoPanel
                    ref="playerRef"
                    :detail="detail"
                    :pending-seek-ms="pendingSeekMs"
                    :video-status="videoStatus"
                    @time-update="currentTime = $event"
                    @pending-seek-handled="pendingSeekMs = null"
                />

                <CreatorTimestampEditor
                    :active-page="activePage"
                    :current-time="currentTime"
                    :current-step="currentStep"
                    @set-start="setStepTime('start')"
                    @set-end="setStepTime('end')"
                    @play-start="playAt(currentStep?.start ?? '00:00:00.000')"
                    @play-end="playAt(currentStep?.end ?? '00:00:00.000')"
                />
            </div>

            <v-card class="creator-editor-right" variant="flat">
                <CreatorEditorToolbar v-model:editor-mode="editorMode" :dirty="dirty" :saving="saving" :save-disabled="!canEnterEditMode" @save="saveDraft" />

                <div v-if="validation" class="creator-parse-line">
                    {{ validation.valid ? `解析成功 · 共 ${validation.stepCount} 个步骤` : '当前内容需要检查' }}
                </div>

                <div class="creator-editor-surface" :class="`creator-editor-surface--${editorMode}`">
                    <CreatorMarkdownEditor v-if="editorMode === 'source' || editorMode === 'split'" v-model:source="source" />
                    <CreatorMarkdownPreview
                        v-if="editorMode === 'preview' || editorMode === 'split'"
                        :source="source"
                        :current-time="currentTime"
                        :active-page="activePage"
                        :tldr-mode="tldrMode"
                        @update:active-page="activePage = $event"
                        @update:tldr-mode="tldrMode = $event"
                        @seek-step="seekPreviewStep"
                        @back-to-current-step="backToCurrentPlaybackStep"
                    />
                </div>

                <CreatorValidationPanel :validation="validation" />
            </v-card>
        </section>

        <div v-if="!withdrawRequired" class="creator-editor-footer">
            <v-btn class="creator-soft-btn" variant="text" prepend-icon="mdi-chevron-left" @click="backToUpload">返回</v-btn>
            <v-btn class="creator-next-btn" color="primary" append-icon="mdi-chevron-right" :disabled="!canContinue" @click="goPreview">
                预览并提交
            </v-btn>
        </div>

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
    </v-container>
</template>
