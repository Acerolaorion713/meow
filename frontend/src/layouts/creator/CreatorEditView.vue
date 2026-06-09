<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import CreatorEditorToolbar from '@/components/creator/CreatorEditorToolbar.vue'
import CreatorMarkdownEditor from '@/components/creator/CreatorMarkdownEditor.vue'
import CreatorMarkdownPreview from '@/components/creator/CreatorMarkdownPreview.vue'
import CreatorTimestampEditor from '@/components/creator/CreatorTimestampEditor.vue'
import CreatorValidationPanel from '@/components/creator/CreatorValidationPanel.vue'
import CreatorVideoPanel from '@/components/creator/CreatorVideoPanel.vue'
import { useCreatorTimestamp } from '@/composables/creator'
import { useCreatorEditor } from '@/composables/creator'
import { ApiRequestError } from '@/utils/api'
import '@/styles/creator.scss'

type EditorMode = 'source' | 'preview' | 'split'

const { tutorialId, detail, source, validation, loading, saving, error, load, save } = useCreatorEditor()
const activePage = ref(1)
const currentTime = ref(0)
const pendingSeekMs = ref<number | null>(null)
const editorMode = ref<EditorMode>('preview')
const tldrMode = ref(false)
const dirty = ref(false)
const actionError = ref<string | null>(null)
const playerRef = ref<{ seekToMs: (ms: number) => void; play: () => void } | null>(null)
let loadedOnce = false

const timestamp = useCreatorTimestamp({ source, activePage, currentTime })
const currentStep = timestamp.currentStep
const videoStatus = computed(() => detail.value?.primaryVideo?.status ?? 'EMPTY')
const canContinue = computed(() => videoStatus.value === 'READY' && validation.value?.valid !== false)
const isPublishedApproved = computed(() => {
    const current = detail.value
    return current !== null && current.status === 'PUBLISHED' && current.reviewStatus === 'APPROVED'
})
const canEnterEditMode = computed(() => !detail.value || (detail.value.status === 'DRAFT' && ['DRAFT', 'REJECTED', 'WITHDRAWN'].includes(detail.value.reviewStatus)) || isPublishedApproved.value)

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

function setStepTime(kind: 'start' | 'end'): void {
    timestamp.replaceStepTime(kind)
    dirty.value = true
}

watch(source, () => {
    if (loadedOnce) dirty.value = true
})

onMounted(async () => {
    await load()
    loadedOnce = true
})
</script>

<template>
    <v-container class="creator-page creator-editor-page" fluid>
        <v-alert v-if="error" type="error" variant="tonal" class="mb-3" :text="error" />
        <v-alert v-if="isPublishedApproved" type="warning" variant="tonal" class="mb-3">
            该教程已发布。保存修改后，教程会暂时从公开页面下架，并需要重新提交审核。
        </v-alert>
        <v-alert v-else-if="detail && !canEnterEditMode" type="warning" variant="tonal" class="mb-3">
            当前状态不可编辑：{{ detail.status }} / {{ detail.reviewStatus }}
        </v-alert>
        <v-alert v-if="actionError" type="error" variant="tonal" class="mb-3" :text="actionError" />
        <v-skeleton-loader v-if="loading" type="article, article" />

        <section v-else class="creator-editor-grid">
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

        <div class="creator-editor-footer">
            <v-btn class="creator-soft-btn" variant="text" prepend-icon="mdi-chevron-left" @click="$router.push(`/creator/${tutorialId}/upload`)">返回</v-btn>
            <v-btn class="creator-next-btn" color="primary" append-icon="mdi-chevron-right" :disabled="!canContinue" @click="$router.push(`/creator/${tutorialId}/preview`)">
                预览并提交
            </v-btn>
        </div>
    </v-container>
</template>
