<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute } from 'vue-router'
import CanvasWorkspace from '@/components/canvas/CanvasWorkspace.vue'
import { useCanvasLayout } from '@/composables/useCanvasLayout'
import { loadPaneStates, useCanvasPersistence } from '@/composables/useCanvasPersistence'
import { useCanvasWorkspace } from '@/composables/useCanvasWorkspace'
import { useFloatingPanes } from '@/composables/useFloatingPanes'
import { useTutorialPlaybackSync } from '@/composables/useTutorialPlaybackSync'
import type { CanvasPaneState, CanvasWidgetKey } from '@/types/canvasLayout'

const route = useRoute()
const tutorialId = computed(() => (route.params.id as string | undefined) ?? 101)
const { canvasStore } = useCanvasWorkspace(tutorialId)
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

useCanvasPersistence({
    layout,
    paneStates,
    hubPosition,
})
</script>

<template>
    <CanvasWorkspace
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
        @update-floating-rect="updateFloatingRect"
        @update-hub-position="hubPosition = $event"
        @toggle-widget="toggleWidget"
        @preset="applyPreset"
        @update-active-page="setActivePage"
        @update-tldr-mode="tldrMode = $event"
        @seek-step="seekTutorialStep"
        @back-to-current-step="backToCurrentPlaybackStep"
    />
</template>
