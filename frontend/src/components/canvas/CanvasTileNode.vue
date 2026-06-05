<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { canvasPaneMeta } from '@/types/canvasLayout'
import type { CanvasDropEdge, CanvasLayoutNode, CanvasWidgetKey } from '@/types/canvasLayout'

const props = defineProps<{
    node: CanvasLayoutNode
    activePane: CanvasWidgetKey
    draggingNodeId: string | null
}>()

const emit = defineEmits<{
    focus: [key: CanvasWidgetKey]
    close: [key: CanvasWidgetKey]
    unpin: [key: CanvasWidgetKey]
    maximize: [key: CanvasWidgetKey]
    'drag-start': [nodeId: string]
    'drag-end': []
    drop: [payload: { sourceNodeId: string; targetNodeId: string; edge: CanvasDropEdge }]
    resize: [payload: { nodeId: string; sizes: number[] }]
}>()

const paneMeta = canvasPaneMeta

const edges: CanvasDropEdge[] = ['top', 'bottom', 'left', 'right']
const hoveredEdge = ref<CanvasDropEdge | null>(null)
const dragging = ref(false)
const groupRef = ref<HTMLElement | null>(null)
const sizes = ref<number[]>([])
const splitKey = computed(() => {
    if (props.node.type === 'window') return props.node.id
    return `${props.node.id}:${props.node.direction}:${props.node.children.map((child) => child.id).join('|')}`
})
const isVerticalSplit = computed(() => props.node.type === 'split' && props.node.direction === 'vertical')

let resizeIndex = -1
let resizeStartCoord = 0
let resizeStartSizes: number[] = []

watch(
    splitKey,
    () => {
        if (props.node.type !== 'split') return
        const node = props.node
        sizes.value =
            node.sizes?.length === node.children.length
                ? [...node.sizes]
                : Array.from({ length: node.children.length }, () => 100 / node.children.length)
    },
    { immediate: true },
)

watch(
    () => (props.node.type === 'split' ? props.node.sizes : undefined),
    (next) => {
        if (props.node.type !== 'split' || next?.length !== props.node.children.length) return
        sizes.value = [...next]
    },
)

function startDrag(event: DragEvent, nodeId: string): void {
    dragging.value = true
    emit('drag-start', nodeId)
    event.dataTransfer?.setData('application/x-meow-canvas-pane', nodeId)
    event.dataTransfer?.setData('text/plain', nodeId)
    if (event.dataTransfer) event.dataTransfer.effectAllowed = 'move'
}

function endDrag(): void {
    dragging.value = false
    hoveredEdge.value = null
    emit('drag-end')
}

function sourceId(event: DragEvent): string {
    const data = event.dataTransfer
    if (!data) return ''
    return data.getData('application/x-meow-canvas-pane') || data.getData('text/plain')
}

function dragOver(event: DragEvent, edge: CanvasDropEdge): void {
    if (props.node.type !== 'window') return
    const source = props.draggingNodeId ?? sourceId(event)
    if (!source || source === props.node.id) return
    hoveredEdge.value = edge
    if (event.dataTransfer) event.dataTransfer.dropEffect = 'move'
}

function dropOnEdge(event: DragEvent, edge: CanvasDropEdge): void {
    if (props.node.type !== 'window') return
    const source = props.draggingNodeId ?? sourceId(event)
    hoveredEdge.value = null
    if (!source || source === props.node.id) return
    emit('drop', { sourceNodeId: source, targetNodeId: props.node.id, edge })
    emit('drag-end')
}

function onResizePointerDown(event: PointerEvent, index: number): void {
    if (props.node.type !== 'split') return
    resizeIndex = index
    resizeStartCoord = isVerticalSplit.value ? event.clientY : event.clientX
    resizeStartSizes = [...sizes.value]
    document.addEventListener('pointermove', onResizePointerMove)
    document.addEventListener('pointerup', onResizePointerUp)
    document.body.classList.add('is-canvas-resizing')
    event.preventDefault()
}

function onResizePointerMove(event: PointerEvent): void {
    if (resizeIndex < 0 || props.node.type !== 'split') return
    const rect = groupRef.value?.getBoundingClientRect()
    if (!rect) return

    const totalPx = isVerticalSplit.value ? rect.height : rect.width
    if (totalPx <= 0) return

    const coord = isVerticalSplit.value ? event.clientY : event.clientX
    const deltaPercent = ((coord - resizeStartCoord) / totalPx) * 100
    const min = 8
    const before = resizeStartSizes[resizeIndex] ?? 0
    const after = resizeStartSizes[resizeIndex + 1] ?? 0
    const pairTotal = before + after

    let nextBefore = Math.max(min, Math.min(pairTotal - min, before + deltaPercent))
    let nextAfter = pairTotal - nextBefore

    if (nextAfter < min) {
        nextAfter = min
        nextBefore = pairTotal - min
    }

    const next = [...resizeStartSizes]
    next[resizeIndex] = nextBefore
    next[resizeIndex + 1] = nextAfter
    sizes.value = next
    emit('resize', { nodeId: props.node.id, sizes: next })
}

function onResizePointerUp(): void {
    resizeIndex = -1
    resizeStartSizes = []
    document.removeEventListener('pointermove', onResizePointerMove)
    document.removeEventListener('pointerup', onResizePointerUp)
    document.body.classList.remove('is-canvas-resizing')
}

onBeforeUnmount(onResizePointerUp)
</script>

<template>
    <div
        v-if="node.type === 'split'"
        :key="splitKey"
        ref="groupRef"
        class="canvas-panel-group"
        :class="{
            'canvas-panel-group--horizontal': node.direction === 'horizontal',
            'canvas-panel-group--vertical': node.direction === 'vertical',
        }"
    >
        <template v-for="(child, index) in node.children" :key="child.id">
            <div
                class="canvas-panel"
                :style="{
                    flexGrow: sizes[index] ?? 100 / node.children.length,
                }"
            >
                <CanvasTileNode
                    :node="child"
                    :active-pane="activePane"
                    :dragging-node-id="draggingNodeId"
                    @focus="emit('focus', $event)"
                    @close="emit('close', $event)"
                    @unpin="emit('unpin', $event)"
                    @maximize="emit('maximize', $event)"
                    @drag-start="emit('drag-start', $event)"
                    @drag-end="emit('drag-end')"
                    @drop="emit('drop', $event)"
                    @resize="emit('resize', $event)"
                >
                    <template v-for="(_, slotName) in $slots" :key="slotName" #[slotName]>
                        <slot :name="slotName" />
                    </template>
                </CanvasTileNode>
            </div>

            <div
                v-if="index < node.children.length - 1"
                class="canvas-resize-handle"
                :class="{
                    'canvas-resize-handle--horizontal': node.direction === 'horizontal',
                    'canvas-resize-handle--vertical': node.direction === 'vertical',
                }"
                @pointerdown="onResizePointerDown($event, index)"
            >
                <div />
            </div>
        </template>
    </div>

    <div
        v-else
        class="canvas-pane"
        :class="{
            'canvas-pane--active': activePane === node.windowId,
            'canvas-pane--dark': paneMeta[node.windowId].dark,
            'canvas-pane--dragging': dragging,
        }"
        @click.capture="emit('focus', node.windowId)"
    >
        <div
            class="canvas-pane__bar"
            :class="{ 'canvas-pane__bar--dark': paneMeta[node.windowId].dark }"
            draggable="true"
            @dragstart="startDrag($event, node.id)"
            @dragend="endDrag"
            @dblclick="emit('maximize', node.windowId)"
        >
            <div class="canvas-pane__title">
                <v-icon :icon="paneMeta[node.windowId].icon" size="14" />
                <span>{{ paneMeta[node.windowId].title }}</span>
            </div>
            <div class="canvas-pane__actions">
                <v-tooltip text="取消固定，浮窗显示" location="bottom">
                    <template #activator="{ props: tooltipProps }">
                        <v-btn
                            v-bind="tooltipProps"
                            class="canvas-pane__action"
                            icon="mdi-pin-off-outline"
                            variant="text"
                            density="compact"
                            size="x-small"
                            aria-label="取消固定，浮窗显示"
                            @pointerdown.stop
                            @click.stop="emit('unpin', node.windowId)"
                        />
                    </template>
                </v-tooltip>
                <v-tooltip text="全屏显示" location="bottom">
                    <template #activator="{ props: tooltipProps }">
                        <v-btn
                            v-bind="tooltipProps"
                            class="canvas-pane__action"
                            icon="mdi-fullscreen"
                            variant="text"
                            density="compact"
                            size="x-small"
                            aria-label="全屏显示"
                            @pointerdown.stop
                            @click.stop="emit('maximize', node.windowId)"
                        />
                    </template>
                </v-tooltip>
                <v-btn
                    class="canvas-pane__action"
                    icon="mdi-close"
                    variant="text"
                    density="compact"
                    size="x-small"
                    aria-label="关闭组件"
                    @pointerdown.stop
                    @click.stop="emit('close', node.windowId)"
                />
            </div>
        </div>

        <div class="canvas-pane__body">
            <slot :name="node.windowId" />
        </div>

        <template v-for="edge in edges" :key="edge">
            <div
                v-if="draggingNodeId && draggingNodeId !== node.id"
                class="canvas-drop-zone"
                :class="[`canvas-drop-zone--${edge}`, { 'canvas-drop-zone--active': hoveredEdge === edge }]"
                @dragenter.prevent="hoveredEdge = edge"
                @dragover.prevent="dragOver($event, edge)"
                @dragleave="hoveredEdge = null"
                @drop.prevent="dropOnEdge($event, edge)"
            />
        </template>
    </div>
</template>

<style scoped>
.canvas-panel-group {
    display: flex;
    width: 100%;
    height: 100%;
    min-width: 0;
    min-height: 0;
}

.canvas-panel-group--horizontal {
    flex-direction: row;
}

.canvas-panel-group--vertical {
    flex-direction: column;
}

.canvas-panel {
    display: flex;
    min-width: 0;
    min-height: 0;
    overflow: hidden;
    flex-grow: 0;
    flex-shrink: 1;
    flex-basis: 0;
}

.canvas-resize-handle {
    position: relative;
    z-index: 30;
    display: flex;
    align-items: center;
    justify-content: center;
    flex: 0 0 12px;
    background: transparent;
    touch-action: none;
}

.canvas-resize-handle--horizontal {
    width: 12px;
    cursor: col-resize;
}

.canvas-resize-handle--vertical {
    height: 12px;
    cursor: row-resize;
}

.canvas-resize-handle > div {
    border-radius: 999px;
    background: rgba(var(--v-theme-on-surface), 0.18);
    transition: background-color 0.15s ease;
}

.canvas-resize-handle--horizontal > div {
    width: 3px;
    height: calc(100% - 20px);
}

.canvas-resize-handle--vertical > div {
    width: calc(100% - 20px);
    height: 3px;
}

.canvas-resize-handle:hover > div,
.canvas-resize-handle:active > div {
    background: rgba(var(--v-theme-primary), 0.75);
}

:global(body.is-canvas-resizing) {
    user-select: none;
    cursor: col-resize;
}

.canvas-pane {
    position: relative;
    display: flex;
    flex-direction: column;
    width: 100%;
    height: 100%;
    min-height: 0;
    overflow: hidden;
    color: rgb(var(--v-theme-on-surface));
    background: rgb(var(--v-theme-surface-container-low));
    border: 1px solid rgba(var(--v-theme-outline-variant), 1);
    border-radius: 18px;
    box-shadow: none;
    transition: border-color 0.2s ease, background-color 0.2s ease, opacity 0.2s ease;
}

.canvas-pane--active {
    border-color: rgba(var(--v-theme-primary), 0.24);
    background: color-mix(in srgb, rgb(var(--v-theme-primary)) 4%, rgb(var(--v-theme-surface-container-low)));
}

.canvas-pane--dark {
    color: rgb(var(--v-theme-inverse-on-surface));
    background: rgb(var(--v-theme-inverse-surface));
    border-color: rgba(var(--v-theme-inverse-on-surface), 0.14);
}

.canvas-pane--dragging {
    opacity: 0.5;
}

.canvas-pane__bar {
    display: flex;
    align-items: center;
    justify-content: space-between;
    height: 38px;
    padding: 0 12px 0 16px;
    flex-shrink: 0;
    border-bottom: 1px solid rgba(var(--v-theme-outline-variant), 1);
    background: rgba(var(--v-theme-on-surface), 0.02);
    cursor: grab;
    user-select: none;
}

.canvas-pane__bar:active {
    cursor: grabbing;
}

.canvas-pane__bar--dark {
    border-bottom-color: rgba(var(--v-theme-inverse-on-surface), 0.12);
    background: rgba(var(--v-theme-inverse-on-surface), 0.04);
}

.canvas-pane__title {
    display: flex;
    align-items: center;
    gap: 8px;
    min-width: 0;
    color: rgba(var(--v-theme-on-surface), 0.68);
    font-size: 11px;
    font-weight: 600;
    letter-spacing: 0.02em;
    text-transform: none;
    pointer-events: none;
}

.canvas-pane__bar--dark .canvas-pane__title {
    color: rgba(var(--v-theme-inverse-on-surface), 0.72);
}

.canvas-pane__title span {
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
}

.canvas-pane__actions {
    display: flex;
    align-items: center;
    gap: 9px;
    flex: 0 0 auto;
}

.canvas-pane__action {
    width: 28px !important;
    height: 28px !important;
    min-width: 28px !important;
    border-radius: 14px !important;
    background: transparent !important;
    color: rgba(var(--v-theme-on-surface), 0.56) !important;
    transition: background-color 0.18s ease, color 0.18s ease, opacity 0.18s ease;
}

.canvas-pane__action:hover {
    color: rgb(var(--v-theme-primary)) !important;
    background: rgba(var(--v-theme-primary), 0.08) !important;
}

.canvas-pane__action:disabled {
    opacity: 0.6;
    transform: none;
}

.canvas-pane__bar--dark .canvas-pane__action {
    color: rgba(255, 255, 255, 0.62) !important;
}

.canvas-pane__body {
    display: flex;
    flex: 1;
    min-height: 0;
    overflow: hidden;
    flex-direction: column;
}

.canvas-drop-zone {
    position: absolute;
    z-index: 50;
    border: 2px solid transparent;
    background: transparent;
    pointer-events: auto;
    transition: background-color 0.14s ease, border-color 0.14s ease;
}

.canvas-drop-zone--top,
.canvas-drop-zone--bottom {
    right: 0;
    left: 0;
    height: 30%;
}

.canvas-drop-zone--top {
    top: 0;
}

.canvas-drop-zone--bottom {
    bottom: 0;
}

.canvas-drop-zone--left,
.canvas-drop-zone--right {
    top: 30%;
    bottom: 30%;
    width: 30%;
}

.canvas-drop-zone--left {
    left: 0;
}

.canvas-drop-zone--right {
    right: 0;
}

.canvas-drop-zone--active {
    border-color: rgb(var(--v-theme-primary));
    background: rgba(var(--v-theme-primary), 0.2);
}

</style>
