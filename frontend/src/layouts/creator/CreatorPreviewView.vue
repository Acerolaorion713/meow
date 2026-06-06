<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import CanvasWorkspace from '@/components/canvas/CanvasWorkspace.vue'
import CreatorPreviewActions from '@/components/creator/CreatorPreviewActions.vue'
import CreatorSubmitSuccessDialog from '@/components/creator/CreatorSubmitSuccessDialog.vue'
import { useCreatorPreviewCanvas } from '@/composables/creator'
import { useCreatorPreview } from '@/composables/creator'
import '@/styles/canvas.scss'
import '@/styles/creator.scss'

const { tutorialId, workspace, blockers, loading, submitted, load, submitReview } = useCreatorPreview()
const router = useRouter()
const successDialog = ref(false)
let redirectTimer: ReturnType<typeof window.setTimeout> | null = null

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

async function handleSubmitReview(): Promise<void> {
    if (blockers.value.length > 0) return
    await submitReview()
    successDialog.value = true
    if (redirectTimer) {
        window.clearTimeout(redirectTimer)
    }
    redirectTimer = window.setTimeout(() => {
        void router.push('/creator')
    }, 1200)
}

onMounted(() => void load())

onBeforeUnmount(() => {
    if (redirectTimer) {
        window.clearTimeout(redirectTimer)
        redirectTimer = null
    }
})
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
            :comments-open="openWidgetList.includes('comments')"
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

        <CreatorPreviewActions
            :tutorial-id="tutorialId"
            :blocked="blockers.length > 0"
            :submitted="submitted"
            @back="router.push(`/creator/${tutorialId}/edit`)"
            @submit="handleSubmitReview"
        />

        <CreatorSubmitSuccessDialog v-model="successDialog" />
    </div>
</template>
