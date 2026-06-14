<script setup lang="ts">
import { useDisplay } from 'vuetify'
import CanvasMobileWorkspace from '@/components/canvas/CanvasMobileWorkspace.vue'
import CanvasStage from '@/components/canvas/CanvasStage.vue'
import type {
    CanvasDropEdge,
    CanvasFloatingRect,
    CanvasHubPosition,
    CanvasLayoutNode,
    CanvasPaneState,
    CanvasPresetKey,
    CanvasWidgetKey,
} from '@/types/canvasLayout'
import '@/styles/canvas.scss'

const { smAndDown } = useDisplay()

defineProps<{
    error: string | null
    hasWorkspace: boolean
    mode?: 'learning' | 'preview'
    readonly?: boolean
    disableProgress?: boolean
    disableInteractions?: boolean
    initialMobileTab?: Exclude<CanvasWidgetKey, 'player'>
    layout: CanvasLayoutNode | null
    activePane: CanvasWidgetKey
    commentsOpen: boolean
    draggingNodeId: string | null
    playerPane: CanvasPaneState
    floatingPanes: CanvasPaneState[]
    floatingBounds: { left: number; top: number; right: number; bottom: number }
    openWidgetList: CanvasWidgetKey[]
    hubPosition: CanvasHubPosition
    activePage: number
    tldrMode: boolean
    tutorialHint: string | null
}>()

const emit = defineEmits<{
    focus: [key: CanvasWidgetKey]
    close: [key: CanvasWidgetKey]
    unpin: [key: CanvasWidgetKey]
    maximize: [key: CanvasWidgetKey]
    dragStart: [nodeId: string]
    dragEnd: []
    drop: [payload: { sourceNodeId: string; targetNodeId: string; edge: CanvasDropEdge }]
    resize: [payload: { nodeId: string; sizes: number[] }]
    pin: [key: CanvasWidgetKey]
    bringToFront: [key: CanvasWidgetKey]
    updateFloatingRect: [key: CanvasWidgetKey, rect: Partial<CanvasFloatingRect>]
    updateHubPosition: [position: CanvasHubPosition]
    toggleWidget: [key: CanvasWidgetKey]
    preset: [key: CanvasPresetKey]
    updateActivePage: [page: number]
    updateTldrMode: [mode: boolean]
    seekStep: [step: { order: number; timeStartMs: number | null }]
    backToCurrentStep: []
}>()
</script>

<template>
    <div class="canvas-workspace">
        <main v-if="error" class="canvas-stage">
            <div class="canvas-error">
                <v-icon icon="mdi-alert-circle-outline" color="error" />
                <span>{{ error }}</span>
            </div>
        </main>

        <CanvasMobileWorkspace
            v-else-if="smAndDown"
            :mode="mode"
            :readonly="readonly"
            :disable-progress="disableProgress"
            :disable-interactions="disableInteractions"
            :initial-tab="initialMobileTab"
            :active-page="activePage"
            :comments-open="commentsOpen"
            :tldr-mode="tldrMode"
            :tutorial-hint="tutorialHint"
            @update-active-page="emit('updateActivePage', $event)"
            @update-tldr-mode="emit('updateTldrMode', $event)"
            @seek-step="emit('seekStep', $event)"
            @back-to-current-step="emit('backToCurrentStep')"
        />

        <CanvasStage
            v-else
            :layout="layout"
            :mode="mode"
            :readonly="readonly"
            :disable-progress="disableProgress"
            :disable-interactions="disableInteractions"
            :active-pane="activePane"
            :comments-open="commentsOpen"
            :dragging-node-id="draggingNodeId"
            :player-pane="playerPane"
            :floating-panes="floatingPanes"
            :floating-bounds="floatingBounds"
            :open-widget-list="openWidgetList"
            :hub-position="hubPosition"
            :active-page="activePage"
            :tldr-mode="tldrMode"
            :tutorial-hint="tutorialHint"
            @focus="emit('focus', $event)"
            @close="emit('close', $event)"
            @unpin="emit('unpin', $event)"
            @maximize="emit('maximize', $event)"
            @drag-start="emit('dragStart', $event)"
            @drag-end="emit('dragEnd')"
            @drop="emit('drop', $event)"
            @resize="emit('resize', $event)"
            @pin="emit('pin', $event)"
            @bring-to-front="emit('bringToFront', $event)"
            @update-floating-rect="(key, rect) => emit('updateFloatingRect', key, rect)"
            @update-hub-position="emit('updateHubPosition', $event)"
            @toggle-widget="emit('toggleWidget', $event)"
            @preset="emit('preset', $event)"
            @update-active-page="emit('updateActivePage', $event)"
            @update-tldr-mode="emit('updateTldrMode', $event)"
            @seek-step="emit('seekStep', $event)"
            @back-to-current-step="emit('backToCurrentStep')"
        />
    </div>
</template>
