<script setup lang="ts">
import CanvasFloatingHub from '@/components/canvas/CanvasFloatingHub.vue'
import CanvasPaneRenderer from '@/components/canvas/CanvasPaneRenderer.vue'
import CanvasTileNode from '@/components/canvas/CanvasTileNode.vue'
import FloatingLayer from '@/components/canvas/FloatingLayer.vue'
import type {
    CanvasDropEdge,
    CanvasFloatingRect,
    CanvasHubPosition,
    CanvasLayoutNode,
    CanvasPaneState,
    CanvasPresetKey,
    CanvasWidgetKey,
} from '@/types/canvasLayout'

defineProps<{
    layout: CanvasLayoutNode
    activePane: CanvasWidgetKey
    commentsOpen: boolean
    draggingNodeId: string | null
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
    <main class="canvas-stage">
        <div class="canvas-layout">
            <CanvasTileNode
                :node="layout"
                :active-pane="activePane"
                :dragging-node-id="draggingNodeId"
                @focus="emit('focus', $event)"
                @close="emit('close', $event)"
                @unpin="emit('unpin', $event)"
                @maximize="emit('maximize', $event)"
                @drag-start="emit('dragStart', $event)"
                @drag-end="emit('dragEnd')"
                @drop="emit('drop', $event)"
                @resize="emit('resize', $event)"
            >
                <template #player>
                    <CanvasPaneRenderer
                        pane="player"
                        :active-page="activePage"
                        :active-pane="activePane"
                        :comments-open="commentsOpen"
                        :tldr-mode="tldrMode"
                        :tutorial-hint="tutorialHint"
                        @update:active-page="emit('updateActivePage', $event)"
                        @update:tldr-mode="emit('updateTldrMode', $event)"
                        @seek-step="emit('seekStep', $event)"
                        @back-to-current-step="emit('backToCurrentStep')"
                    />
                </template>

                <template #tutorial>
                    <CanvasPaneRenderer
                        pane="tutorial"
                        :active-page="activePage"
                        :active-pane="activePane"
                        :comments-open="commentsOpen"
                        :tldr-mode="tldrMode"
                        :tutorial-hint="tutorialHint"
                        @update:active-page="emit('updateActivePage', $event)"
                        @update:tldr-mode="emit('updateTldrMode', $event)"
                        @seek-step="emit('seekStep', $event)"
                        @back-to-current-step="emit('backToCurrentStep')"
                    />
                </template>

                <template #info>
                    <CanvasPaneRenderer
                        pane="info"
                        :active-page="activePage"
                        :active-pane="activePane"
                        :comments-open="commentsOpen"
                        :tldr-mode="tldrMode"
                        :tutorial-hint="tutorialHint"
                        @update:active-page="emit('updateActivePage', $event)"
                        @update:tldr-mode="emit('updateTldrMode', $event)"
                        @seek-step="emit('seekStep', $event)"
                        @back-to-current-step="emit('backToCurrentStep')"
                    />
                </template>

                <template #notes>
                    <CanvasPaneRenderer
                        pane="notes"
                        :active-page="activePage"
                        :active-pane="activePane"
                        :comments-open="commentsOpen"
                        :tldr-mode="tldrMode"
                        :tutorial-hint="tutorialHint"
                        @update:active-page="emit('updateActivePage', $event)"
                        @update:tldr-mode="emit('updateTldrMode', $event)"
                        @seek-step="emit('seekStep', $event)"
                        @back-to-current-step="emit('backToCurrentStep')"
                    />
                </template>

                <template #comments>
                    <CanvasPaneRenderer
                        pane="comments"
                        :active-page="activePage"
                        :active-pane="activePane"
                        :comments-open="commentsOpen"
                        :tldr-mode="tldrMode"
                        :tutorial-hint="tutorialHint"
                        @update:active-page="emit('updateActivePage', $event)"
                        @update:tldr-mode="emit('updateTldrMode', $event)"
                        @seek-step="emit('seekStep', $event)"
                        @back-to-current-step="emit('backToCurrentStep')"
                    />
                </template>
            </CanvasTileNode>
        </div>
    </main>

    <FloatingLayer
        :panes="floatingPanes"
        :bounds="floatingBounds"
        @pin="emit('pin', $event)"
        @close="emit('close', $event)"
        @focus="emit('bringToFront', $event)"
        @maximize="emit('maximize', $event)"
        @update-rect="(key, rect) => emit('updateFloatingRect', key, rect)"
    >
        <template #player>
            <CanvasPaneRenderer
                pane="player"
                :active-page="activePage"
                :active-pane="activePane"
                :comments-open="commentsOpen"
                :tldr-mode="tldrMode"
                :tutorial-hint="tutorialHint"
                @update:active-page="emit('updateActivePage', $event)"
                @update:tldr-mode="emit('updateTldrMode', $event)"
                @seek-step="emit('seekStep', $event)"
                @back-to-current-step="emit('backToCurrentStep')"
            />
        </template>

        <template #tutorial>
            <CanvasPaneRenderer
                pane="tutorial"
                :active-page="activePage"
                :active-pane="activePane"
                :comments-open="commentsOpen"
                :tldr-mode="tldrMode"
                :tutorial-hint="tutorialHint"
                @update:active-page="emit('updateActivePage', $event)"
                @update:tldr-mode="emit('updateTldrMode', $event)"
                @seek-step="emit('seekStep', $event)"
                @back-to-current-step="emit('backToCurrentStep')"
            />
        </template>

        <template #info>
            <CanvasPaneRenderer
                pane="info"
                :active-page="activePage"
                :active-pane="activePane"
                :comments-open="commentsOpen"
                :tldr-mode="tldrMode"
                :tutorial-hint="tutorialHint"
                @update:active-page="emit('updateActivePage', $event)"
                @update:tldr-mode="emit('updateTldrMode', $event)"
                @seek-step="emit('seekStep', $event)"
                @back-to-current-step="emit('backToCurrentStep')"
            />
        </template>

        <template #notes>
            <CanvasPaneRenderer
                pane="notes"
                :active-page="activePage"
                :active-pane="activePane"
                :comments-open="commentsOpen"
                :tldr-mode="tldrMode"
                :tutorial-hint="tutorialHint"
                @update:active-page="emit('updateActivePage', $event)"
                @update:tldr-mode="emit('updateTldrMode', $event)"
                @seek-step="emit('seekStep', $event)"
                @back-to-current-step="emit('backToCurrentStep')"
            />
        </template>

        <template #comments>
            <CanvasPaneRenderer
                pane="comments"
                :active-page="activePage"
                :active-pane="activePane"
                :comments-open="commentsOpen"
                :tldr-mode="tldrMode"
                :tutorial-hint="tutorialHint"
                @update:active-page="emit('updateActivePage', $event)"
                @update:tldr-mode="emit('updateTldrMode', $event)"
                @seek-step="emit('seekStep', $event)"
                @back-to-current-step="emit('backToCurrentStep')"
            />
        </template>
    </FloatingLayer>

    <CanvasFloatingHub
        :position="hubPosition"
        :open-widgets="openWidgetList"
        @update:position="emit('updateHubPosition', $event)"
        @toggle="emit('toggleWidget', $event)"
        @preset="emit('preset', $event)"
    />
</template>
