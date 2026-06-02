<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import CanvasWorkspace from '@/components/canvas/CanvasWorkspace.vue'
import { useCanvasLayout } from '@/composables/canvas/useCanvasLayout'
import { loadPaneStates, useCanvasPersistence } from '@/composables/canvas/useCanvasPersistence'
import { useFloatingPanes } from '@/composables/canvas/useFloatingPanes'
import { useTutorialPlaybackSync } from '@/composables/canvas/useTutorialPlaybackSync'
import { useCreatorPreview } from '@/composables/useCreatorPreview'
import { useCanvasStore } from '@/stores/canvasStore'
import { useTutorialPlayerStore } from '@/stores/tutorialPlayer'
import type { CanvasCommentPage, CanvasWorkspaceData } from '@/types/canvas'
import type { CanvasPaneState, CanvasWidgetKey } from '@/types/canvasLayout'
import '@/styles/canvas.scss'
import '@/styles/creator.scss'

const { tutorialId, workspace, blockers, loading, submitted, load, submitReview } = useCreatorPreview()
const router = useRouter()
const canvasStore = useCanvasStore()
const tutorialStore = useTutorialPlayerStore()
const successDialog = ref(false)

const {
    activePage,
    tldrMode,
    tutorialHint,
    setActivePage,
    seekTutorialStep,
    backToCurrentPlaybackStep,
} = useTutorialPlaybackSync()

const paneStates = ref<Record<CanvasWidgetKey, CanvasPaneState>>(loadPaneStates())
const {
    layout,
    activePane,
    draggingNodeId,
    hasWorkspace,
    insertPaneToDefaultArea,
    handleDrop,
    handleResize,
    applyPreset,
} = useCanvasLayout(paneStates)
const {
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
} = useFloatingPanes({
    layout,
    activePane,
    paneStates,
    insertPaneToDefaultArea,
})
hubPosition.value = { x: Math.max(24, Math.round(window.innerWidth / 2 - 28)), y: Math.max(180, Math.round(window.innerHeight * 0.7)) }
useCanvasPersistence({
    layout,
    paneStates,
    hubPosition,
})

const previewWorkspace = computed(() => workspace.value)

function withPreviewCounts(value: CanvasWorkspaceData): CanvasWorkspaceData {
    return {
        ...value,
        tutorial: {
            ...value.tutorial,
            stats: {
                ...value.tutorial.stats,
                likeCount: 0,
                commentCount: 0,
                saveCount: 0,
                favoriteCount: 0,
            },
        },
        viewerState: value.viewerState
            ? {
                  ...value.viewerState,
                  liked: false,
                  saved: false,
                  favorited: false,
                  lastPositionMs: 0,
                  progressPercent: 0,
                  currentStepIndex: null,
              }
            : null,
        progress: {
            lastPositionMs: 0,
            progressPercent: 0,
            currentStepIndex: null,
            currentTimeMs: 0,
            updatedAt: null,
        },
    }
}

watch(previewWorkspace, (value) => {
    if (!value) return
    const nextWorkspace = withPreviewCounts(value)
    canvasStore.tutorialId = tutorialId.value
    canvasStore.workspace = nextWorkspace
    canvasStore.comments = {
        items: [],
        page: 1,
        size: 20,
        total: 0,
        hasNext: false,
        hasMore: false,
    } satisfies CanvasCommentPage
    canvasStore.error = null
    canvasStore.commentsError = null
    tutorialStore.loadWorkspace(nextWorkspace)
    applyPreset('follow')
})

async function handleSubmitReview(): Promise<void> {
    if (blockers.value.length > 0) return
    await submitReview()
    successDialog.value = true
    window.setTimeout(() => {
        void router.push('/creator')
    }, 1200)
}

onMounted(() => void load())
</script>

<template>
    <div class="creator-preview-canvas-page">
        <v-alert v-if="blockers.length" type="warning" variant="tonal" class="creator-preview-alert">
            <div v-for="blocker in blockers" :key="blocker">{{ blocker }}</div>
        </v-alert>
        <v-skeleton-loader v-if="loading" class="creator-preview-loader" type="article, article" />

        <CanvasWorkspace
            v-else
            :error="canvasStore.error"
            :has-workspace="hasWorkspace"
            :layout="layout"
            :active-pane="activePane"
            :dragging-node-id="draggingNodeId"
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

        <div class="creator-preview-actions">
            <v-btn class="creator-soft-btn" variant="outlined" prepend-icon="mdi-chevron-left" @click="$router.push(`/creator/${tutorialId}/edit`)">返回编辑</v-btn>
            <v-btn class="creator-next-btn" color="primary" append-icon="mdi-send-outline" :disabled="blockers.length > 0 || submitted" @click="handleSubmitReview">提交审核</v-btn>
        </div>

        <v-dialog v-model="successDialog" width="360" persistent>
            <v-card class="creator-submit-dialog" variant="flat">
                <v-icon icon="mdi-check-circle" color="success" size="44" />
                <h3>提交成功</h3>
                <p>教程已提交审核，正在返回创作中心。</p>
            </v-card>
        </v-dialog>
    </div>
</template>
