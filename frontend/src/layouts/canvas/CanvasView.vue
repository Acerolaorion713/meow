<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { useDisplay } from 'vuetify'
import CanvasWorkspace from '@/components/canvas/CanvasWorkspace.vue'
import { useCanvasLayout } from '@/composables/canvas/useCanvasLayout'
import { loadPaneStates, useCanvasPersistence } from '@/composables/canvas/useCanvasPersistence'
import { useCanvasWorkspace } from '@/composables/canvas/useCanvasWorkspace'
import { useFloatingPanes } from '@/composables/canvas/useFloatingPanes'
import { useTutorialPlaybackSync } from '@/composables/canvas/useTutorialPlaybackSync'
import AppSidebar from '@/layouts/app/AppSidebar.vue'
import AppTopBar from '@/layouts/app/AppTopBar.vue'
import type { CanvasPaneState, CanvasWidgetKey } from '@/types/canvasLayout'

const { mdAndDown } = useDisplay()
const drawer = ref(false)

watch(
    () => mdAndDown.value,
    (isMobile) => {
        if (!isMobile) drawer.value = false
    },
)

function toggleDrawer(): void {
    drawer.value = !drawer.value
}

const route = useRoute()
const tutorialId = computed(() => (route.params.id as string | undefined) ?? '101')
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
    openPane,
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

const commentsOpen = computed(() => paneStates.value.comments.visible)

function openCommentsPane(): void {
    openPane('comments')
    activePane.value = 'comments'
}

function handleOpenCommentsEvent(): void {
    openCommentsPane()
}

function toggleCommentsPane(): void {
    if (commentsOpen.value) {
        closePane('comments')
        return
    }
    openCommentsPane()
}

function handleToggleCommentsEvent(): void {
    toggleCommentsPane()
}

watch(
    () => route.query.panel,
    (panel) => {
        if (panel === 'comments') {
            openCommentsPane()
        }
    },
    { immediate: true },
)

onMounted(() => {
    window.addEventListener('meow:canvas-open-comments', handleOpenCommentsEvent)
    window.addEventListener('meow:canvas-toggle-comments', handleToggleCommentsEvent)
})

onBeforeUnmount(() => {
    window.removeEventListener('meow:canvas-open-comments', handleOpenCommentsEvent)
    window.removeEventListener('meow:canvas-toggle-comments', handleToggleCommentsEvent)
})

useCanvasPersistence({
    layout,
    paneStates,
    hubPosition,
})
</script>

<template>
    <v-app class="app-shell">
        <v-layout class="app-layout">
            <AppTopBar @toggle-drawer="toggleDrawer" />

            <v-navigation-drawer
                v-model="drawer"
                :temporary="true"
                width="228"
                class="meow-surface"
            >
                <AppSidebar />
            </v-navigation-drawer>

            <v-main class="canvas-main">
                <CanvasWorkspace
                    :error="canvasStore.error"
                    :has-workspace="hasWorkspace"
                    :layout="layout"
                    :active-pane="activePane"
                    :comments-open="commentsOpen"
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
            </v-main>
        </v-layout>
    </v-app>
</template>

<style scoped>
.canvas-main {
    padding-top: var(--v-layout-top);
    overflow: hidden;
    height: 100vh;
}
</style>
