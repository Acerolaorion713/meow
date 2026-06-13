<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { useDisplay } from 'vuetify'
import CanvasWorkspace from '@/components/canvas/CanvasWorkspace.vue'
import { useCanvasLayout } from '@/composables/canvas'
import { loadPaneStates, useCanvasPersistence } from '@/composables/canvas'
import { useCanvasWorkspace } from '@/composables/canvas'
import { useFloatingPanes } from '@/composables/canvas'
import { useTutorialPlaybackSync } from '@/composables/canvas'
import AppSidebar from '@/layouts/app/AppSidebar.vue'
import AppTopBar from '@/layouts/app/AppTopBar.vue'
import type { CanvasPaneState, CanvasWidgetKey } from '@/types/canvasLayout'

const { mdAndDown } = useDisplay()
const drawer = ref(false)
const isRail = ref(true)

watch(
    () => mdAndDown.value,
    (isMobile) => {
        if (isMobile) {
            drawer.value = false
        }
    },
    { immediate: true },
)

function toggleDrawer(): void {
    if (mdAndDown.value) {
        drawer.value = !drawer.value
        return
    }
    isRail.value = !isRail.value
}

const route = useRoute()
const tutorialId = computed(() => String(route.params.id ?? ''))
const initialMobileTab = computed(() => (route.query.panel === 'comments' ? 'comments' : 'tutorial'))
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
    rememberPanePlacement,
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
    rememberPanePlacement,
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
    isRail.value = true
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
    <v-layout class="app-layout app-shell">
        <AppTopBar @toggle-drawer="toggleDrawer" />

        <v-navigation-drawer
            v-if="!mdAndDown || drawer"
            :model-value="mdAndDown ? drawer : true"
            :temporary="mdAndDown"
            :permanent="!mdAndDown"
            :rail="!mdAndDown && isRail"
            width="228"
            rail-width="72"
            class="meow-surface"
            @update:model-value="drawer = $event"
        >
            <AppSidebar />
        </v-navigation-drawer>

        <v-main class="canvas-main">
            <CanvasWorkspace
                :error="canvasStore.error"
                :has-workspace="hasWorkspace"
                :initial-mobile-tab="initialMobileTab"
                :layout="layout"
                :active-pane="activePane"
                :comments-open="commentsOpen"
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
</template>

<style scoped>
.canvas-main {
    overflow: hidden;
    min-height: 0;
}

@media (max-width: 959px) {
    .canvas-main {
        overflow: auto;
    }
}
</style>
