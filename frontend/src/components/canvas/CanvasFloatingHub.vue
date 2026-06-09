<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import type { CanvasHubEdge, CanvasHubPosition, CanvasPresetKey, CanvasWidgetKey } from '@/types/canvasLayout'

type HubMode = 'main' | 'presets'

interface HubItem {
    key: string
    label: string
    icon: string
    active?: boolean
    action: () => void
}

const HUB_SIZE = 56
const HUB_MIN_Y = 80
const HUB_SIDE_GAP = 24
const HUB_BOTTOM_GAP = 24
const VIEWPORT_GAP = 12

const props = defineProps<{
    openWidgets: CanvasWidgetKey[]
    position: CanvasHubPosition
}>()

const emit = defineEmits<{
    toggle: [key: CanvasWidgetKey]
    preset: [key: CanvasPresetKey]
    'update:position': [position: CanvasHubPosition]
}>()

const expanded = ref(false)
const mode = ref<HubMode>('main')
const hovering = ref(false)
const dragging = ref(false)
const moved = ref(false)
const dragPoint = ref<{ x: number; y: number } | null>(null)
const pendingPosition = ref<CanvasHubPosition | null>(null)

let startPointer = { x: 0, y: 0 }
let startDragPoint = { x: 0, y: 0 }
let lastPointer = { x: 0, y: 0 }

const widgetItems: { key: CanvasWidgetKey; label: string; icon: string }[] = [
    { key: 'player', label: 'Video', icon: 'mdi-video' },
    { key: 'tutorial', label: 'Tutorial', icon: 'mdi-file-document-outline' },
    { key: 'info', label: 'Info', icon: 'mdi-information-outline' },
    { key: 'notes', label: 'Notes', icon: 'mdi-notebook-edit-outline' },
    { key: 'comments', label: 'Comments', icon: 'mdi-message-text-outline' },
]

const presetItems: { key: CanvasPresetKey; label: string; icon: string }[] = [
    { key: 'immersive', label: 'Immersive', icon: 'mdi-fullscreen' },
    { key: 'follow', label: 'Follow', icon: 'mdi-dock-left' },
    { key: 'doing', label: 'Doing', icon: 'mdi-view-grid-outline' },
    { key: 'reproduce', label: 'Reproduce', icon: 'mdi-dock-right' },
]

const visualPosition = computed<CanvasHubPosition>(() => {
    if (dragging.value && dragPoint.value) {
        return snapPositionFromPointer({
            x: dragPoint.value.x + HUB_SIZE / 2,
            y: dragPoint.value.y + HUB_SIZE / 2,
        })
    }

    return pendingPosition.value ?? normalizePosition(props.position)
})
const edge = computed<CanvasHubEdge>(() => visualPosition.value.edge)
const isHorizontalEdge = computed(() => edge.value === 'top' || edge.value === 'bottom')
const normalizedOffset = computed(() => visualPosition.value.offset)
const isPeeking = computed(() => !hovering.value && !expanded.value && !dragging.value)
const menuIsHorizontal = computed(() => isHorizontalEdge.value)
const tooltipLocation = computed(() => {
    if (edge.value === 'top') return 'bottom'
    if (edge.value === 'bottom') return 'top'
    if (edge.value === 'left') return 'right'
    return 'left'
})

const items = computed<HubItem[]>(() => {
    if (mode.value === 'presets') {
        return [
            {
                key: 'back',
                label: 'Back',
                icon: menuIsHorizontal.value ? 'mdi-chevron-left' : inwardChevron(edge.value),
                action: () => {
                    mode.value = 'main'
                },
            },
            ...presetItems.map((item) => ({
                ...item,
                action: () => {
                    emit('preset', item.key)
                    expanded.value = false
                    mode.value = 'main'
                },
            })),
        ]
    }

    return [
        ...widgetItems.map((item) => ({
            ...item,
            active: props.openWidgets.includes(item.key),
            action: () => {
                emit('toggle', item.key)
            },
        })),
        {
            key: 'presets',
            label: 'Layouts',
            icon: 'mdi-layers-outline',
            action: () => {
                mode.value = 'presets'
            },
        },
    ]
})

const hubStyle = computed<Record<string, string>>(() => {
    if (dragging.value && dragPoint.value) {
        return {
            left: px(dragPoint.value.x),
            right: 'auto',
            top: px(dragPoint.value.y),
            bottom: 'auto',
        }
    }

    if (edge.value === 'left') {
        return { left: '0px', right: 'auto', top: px(normalizedOffset.value), bottom: 'auto' }
    }
    if (edge.value === 'right') {
        return { left: 'auto', right: '0px', top: px(normalizedOffset.value), bottom: 'auto' }
    }
    if (edge.value === 'top') {
        return { left: px(normalizedOffset.value), right: 'auto', top: '0px', bottom: 'auto' }
    }
    return { left: px(normalizedOffset.value), right: 'auto', top: 'auto', bottom: '0px' }
})

const menuStyle = computed<Record<string, string>>(() => {
    const point = hubPointFromPosition(visualPosition.value)
    return {
        left: px(point.x),
        top: px(point.y),
        width: px(HUB_SIZE),
        height: px(HUB_SIZE),
        maxWidth: `calc(100vw - ${String(VIEWPORT_GAP * 2)}px)`,
        maxHeight: `calc(100vh - ${String(VIEWPORT_GAP * 2)}px)`,
    }
})

function px(value: number): string {
    return `${String(value)}px`
}

function clamp(value: number, min: number, max: number): number {
    return Math.min(Math.max(value, min), Math.max(min, max))
}

function clampVerticalOffset(offset: number): number {
    const maxY = Math.max(HUB_MIN_Y, window.innerHeight - HUB_SIZE - HUB_BOTTOM_GAP)
    return clamp(offset, HUB_MIN_Y, maxY)
}

function clampHorizontalOffset(offset: number): number {
    const maxX = Math.max(HUB_SIDE_GAP, window.innerWidth - HUB_SIZE - HUB_SIDE_GAP)
    return clamp(offset, HUB_SIDE_GAP, maxX)
}

function clampOffset(nextEdge: CanvasHubEdge, offset: number): number {
    return nextEdge === 'top' || nextEdge === 'bottom' ? clampHorizontalOffset(offset) : clampVerticalOffset(offset)
}

function inwardChevron(nextEdge: CanvasHubEdge): string {
    if (nextEdge === 'left') return 'mdi-chevron-right'
    if (nextEdge === 'right') return 'mdi-chevron-left'
    if (nextEdge === 'top') return 'mdi-chevron-down'
    return 'mdi-chevron-up'
}

function arcDegreesForPosition(index: number, count: number): number {
    const position = hubPointFromPosition(visualPosition.value)
    const nearLeft = position.x <= HUB_SIDE_GAP
    const nearRight = position.x >= window.innerWidth - HUB_SIZE - HUB_SIDE_GAP
    const nearTop = position.y <= HUB_MIN_Y
    const nearBottom = position.y >= window.innerHeight - HUB_SIZE - HUB_BOTTOM_GAP

    let start = -76
    let end = 76
    if (edge.value === 'right') {
        start = 104
        end = 256
    } else if (edge.value === 'top') {
        start = 14
        end = 166
    } else if (edge.value === 'bottom') {
        start = 194
        end = 346
    }

    if ((edge.value === 'left' && nearTop) || (edge.value === 'top' && nearLeft)) {
        start = 4
        end = 104
    } else if ((edge.value === 'right' && nearTop) || (edge.value === 'top' && nearRight)) {
        start = 76
        end = 176
    } else if ((edge.value === 'left' && nearBottom) || (edge.value === 'bottom' && nearLeft)) {
        start = -104
        end = -4
    } else if ((edge.value === 'right' && nearBottom) || (edge.value === 'bottom' && nearRight)) {
        start = 184
        end = 284
    }

    if (count <= 1) return (start + end) / 2
    return start + ((end - start) * index) / (count - 1)
}

function itemArcStyle(index: number): Record<string, string> {
    const count = items.value.length
    const radius = clamp(104 - Math.max(0, count - 5) * 3, 84, 104)
    const degrees = arcDegreesForPosition(index, count)
    const radians = (degrees * Math.PI) / 180
    const x = Math.cos(radians) * radius
    const y = Math.sin(radians) * radius

    return {
        '--action-x': px(x),
        '--action-y': px(y),
    }
}

function normalizePosition(position: CanvasHubPosition): CanvasHubPosition {
    return {
        edge: position.edge,
        offset: clampOffset(position.edge, position.offset),
    }
}

function currentPosition(patch: Partial<CanvasHubPosition> = {}): CanvasHubPosition {
    const base = normalizePosition(props.position)
    const nextEdge = patch.edge ?? base.edge
    return {
        edge: nextEdge,
        offset: clampOffset(nextEdge, patch.offset ?? base.offset),
    }
}

function hubPointFromPosition(position: CanvasHubPosition): { x: number; y: number } {
    const nextEdge = position.edge
    const nextOffset = clampOffset(nextEdge, position.offset)
    if (nextEdge === 'left') return { x: 0, y: nextOffset }
    if (nextEdge === 'right') return { x: window.innerWidth - HUB_SIZE, y: nextOffset }
    if (nextEdge === 'top') return { x: nextOffset, y: 0 }
    return { x: nextOffset, y: window.innerHeight - HUB_SIZE }
}

function edgeFromPointer(pointer: { x: number; y: number }): CanvasHubEdge {
    const distances: Record<CanvasHubEdge, number> = {
        left: pointer.x,
        right: window.innerWidth - pointer.x,
        top: pointer.y,
        bottom: window.innerHeight - pointer.y,
    }

    return (Object.entries(distances) as [CanvasHubEdge, number][]).reduce((nearest, candidate) =>
        candidate[1] < nearest[1] ? candidate : nearest,
    )[0]
}

function snapPositionFromPointer(pointer: { x: number; y: number }): CanvasHubPosition {
    const nextEdge = edgeFromPointer(pointer)
    const offset = nextEdge === 'left' || nextEdge === 'right' ? pointer.y - HUB_SIZE / 2 : pointer.x - HUB_SIZE / 2
    return {
        edge: nextEdge,
        offset: clampOffset(nextEdge, offset),
    }
}

function onPointerDown(event: PointerEvent): void {
    dragging.value = true
    moved.value = false
    lastPointer = { x: event.clientX, y: event.clientY }
    startPointer = { x: event.clientX, y: event.clientY }
    startDragPoint = hubPointFromPosition(currentPosition())
    dragPoint.value = { ...startDragPoint }
    window.addEventListener('pointermove', onPointerMove)
    window.addEventListener('pointerup', onPointerUp)
    ;(event.currentTarget as HTMLElement).setPointerCapture(event.pointerId)
}

function onPointerMove(event: PointerEvent): void {
    if (!dragging.value) return
    lastPointer = { x: event.clientX, y: event.clientY }
    const dx = event.clientX - startPointer.x
    const dy = event.clientY - startPointer.y
    if (Math.abs(dx) + Math.abs(dy) > 4) moved.value = true
    dragPoint.value = {
        x: clamp(startDragPoint.x + dx, 0, window.innerWidth - HUB_SIZE),
        y: clamp(startDragPoint.y + dy, 0, window.innerHeight - HUB_SIZE),
    }
}

function onPointerUp(): void {
    if (!dragging.value) return
    dragging.value = false
    dragPoint.value = null
    window.removeEventListener('pointermove', onPointerMove)
    window.removeEventListener('pointerup', onPointerUp)
    if (moved.value) {
        const next = snapPositionFromPointer(lastPointer)
        pendingPosition.value = next
        emit('update:position', next)
    }
}

function toggleHub(): void {
    if (moved.value) return
    expanded.value = !expanded.value
    mode.value = 'main'
}

function closeHub(): void {
    expanded.value = false
    mode.value = 'main'
}

function handleDocumentPointerDown(event: PointerEvent): void {
    const target = event.target as HTMLElement | null
    if (target?.closest('.canvas-floating-hub')) return
    closeHub()
}

function handleKeydown(event: KeyboardEvent): void {
    if (event.key === 'Escape') closeHub()
}

function handleResize(): void {
    const next = currentPosition()
    if (next.offset !== props.position.offset || next.edge !== props.position.edge) {
        emit('update:position', next)
    }
}

onMounted(() => {
    document.addEventListener('pointerdown', handleDocumentPointerDown)
    document.addEventListener('keydown', handleKeydown)
    window.addEventListener('resize', handleResize)
    handleResize()
})

watch(
    () => props.position,
    (position) => {
        const normalized = normalizePosition(position)
        if (pendingPosition.value?.edge === normalized.edge && pendingPosition.value.offset === normalized.offset) {
            pendingPosition.value = null
        }
    },
    { deep: true },
)

onBeforeUnmount(() => {
    document.removeEventListener('pointerdown', handleDocumentPointerDown)
    document.removeEventListener('keydown', handleKeydown)
    window.removeEventListener('resize', handleResize)
    window.removeEventListener('pointermove', onPointerMove)
    window.removeEventListener('pointerup', onPointerUp)
})
</script>

<template>
    <Teleport to="body">
        <div
            class="canvas-floating-hub"
            :class="[
                `edge-${edge}`,
                {
                    'is-peeking': isPeeking,
                    'is-expanded': expanded,
                    'is-dragging': dragging,
                    'is-horizontal': menuIsHorizontal,
                },
            ]"
            :style="hubStyle"
            @mouseenter="hovering = true"
            @mouseleave="hovering = false"
        >
            <v-card
                v-if="expanded"
                class="canvas-floating-hub__menu"
                :class="[`edge-${edge}`, menuIsHorizontal ? 'menu-horizontal' : 'menu-vertical']"
                :style="menuStyle"
                variant="flat"
            >
                <v-tooltip
                    v-for="(item, index) in items"
                    :key="item.key"
                    :text="item.label"
                    :location="tooltipLocation"
                    open-delay="180"
                >
                    <template #activator="{ props: tooltipProps }">
                        <v-btn
                            v-bind="tooltipProps"
                            class="canvas-floating-hub__item"
                            :class="{
                                'canvas-floating-hub__item--active': item.active,
                                'canvas-floating-hub__item--icon-only': true,
                            }"
                            :aria-label="item.label"
                            :style="itemArcStyle(index)"
                            variant="text"
                            rounded="pill"
                            @click.stop="item.action"
                        >
                            <v-icon :icon="item.icon" size="20" />
                            <span>{{ item.label }}</span>
                        </v-btn>
                    </template>
                </v-tooltip>
            </v-card>

            <v-btn
                class="canvas-floating-hub__main"
                :class="{ 'canvas-floating-hub__main--open': expanded }"
                icon
                size="large"
                aria-label="Canvas tools"
                :aria-expanded="expanded"
                @pointerdown="onPointerDown"
                @click.stop="toggleHub"
            >
                <v-icon :icon="expanded ? 'mdi-close' : 'mdi-tune-variant'" size="26" />
            </v-btn>
        </div>
    </Teleport>
</template>

<style scoped>
.canvas-floating-hub {
    position: fixed;
    z-index: 2200;
    width: 56px;
    height: 56px;
    touch-action: none;
    isolation: isolate;
    transition:
        left 0.2s ease,
        right 0.2s ease,
        top 0.2s ease,
        bottom 0.2s ease,
        transform 0.2s ease;
}

.canvas-floating-hub.edge-left {
    transform-origin: left center;
}

.canvas-floating-hub.edge-right {
    transform-origin: right center;
}

.canvas-floating-hub.edge-top {
    transform-origin: center top;
}

.canvas-floating-hub.edge-bottom {
    transform-origin: center bottom;
}

.canvas-floating-hub.edge-left.is-peeking {
    transform: translateX(-50%);
}

.canvas-floating-hub.edge-right.is-peeking {
    transform: translateX(50%);
}

.canvas-floating-hub.edge-top.is-peeking {
    transform: translateY(-50%);
}

.canvas-floating-hub.edge-bottom.is-peeking {
    transform: translateY(50%);
}

.canvas-floating-hub:not(.is-peeking) {
    transform: none;
}

.canvas-floating-hub.is-dragging {
    transition: none;
}

.canvas-floating-hub__main {
    position: relative;
    z-index: 2;
    width: 56px !important;
    height: 56px !important;
    min-width: 56px !important;
    border: 1px solid rgba(var(--v-theme-primary), 0.28);
    border-radius: 50% !important;
    background: rgb(var(--v-theme-primary)) !important;
    color: rgb(var(--v-theme-on-primary)) !important;
    box-shadow: none;
    cursor: grab;
    overflow: hidden;
    transition:
        background-color 0.18s ease,
        border-color 0.18s ease,
        color 0.18s ease;
}

.canvas-floating-hub__main:hover {
    background: color-mix(in srgb, rgb(var(--v-theme-primary)) 92%, white) !important;
}

.canvas-floating-hub__main:active,
.canvas-floating-hub.is-dragging .canvas-floating-hub__main {
    cursor: grabbing;
}

.canvas-floating-hub__main--open {
    background: rgb(var(--v-theme-on-surface)) !important;
    color: rgb(var(--v-theme-surface)) !important;
}

.canvas-floating-hub__main :deep(.v-btn__overlay),
.canvas-floating-hub__main :deep(.v-btn__underlay) {
    border-radius: 50% !important;
}

.canvas-floating-hub__menu {
    position: fixed;
    display: block;
    overflow: visible;
    padding: 0;
    border: 0;
    border-radius: 0 !important;
    background: transparent;
    box-shadow: none;
    backdrop-filter: none;
}

.canvas-floating-hub__item {
    position: absolute;
    top: 6px;
    left: 6px;
    justify-content: center;
    width: 44px !important;
    min-width: 44px !important;
    height: 44px !important;
    min-height: 44px;
    padding: 0 !important;
    border: 1px solid rgba(var(--v-theme-on-surface), 0.08);
    background: rgb(var(--v-theme-surface-container-high)) !important;
    color: rgba(var(--v-theme-on-surface), 0.72) !important;
    font-size: 0.82rem;
    font-weight: 600;
    letter-spacing: 0;
    text-transform: none;
    box-shadow: none;
    backdrop-filter: none;
    transform: translate(var(--action-x), var(--action-y));
    transition:
        background-color 0.16s ease,
        border-color 0.16s ease,
        color 0.16s ease,
        transform 0.18s ease;
}

.canvas-floating-hub__item--icon-only {
    border-radius: 50% !important;
}

.canvas-floating-hub__item :deep(.v-btn__content) {
    display: flex;
    justify-content: center;
    gap: 0;
    width: 100%;
}

.canvas-floating-hub__item--icon-only span {
    display: none;
}

.canvas-floating-hub__item:hover {
    border-color: rgba(var(--v-theme-primary), 0.2);
    background: color-mix(in srgb, rgb(var(--v-theme-primary)) 10%, rgb(var(--v-theme-surface-container-high))) !important;
    color: rgb(var(--v-theme-primary)) !important;
}

.canvas-floating-hub__item--active {
    border-color: rgba(var(--v-theme-primary), 0.24);
    background: color-mix(in srgb, rgb(var(--v-theme-primary)) 14%, rgb(var(--v-theme-surface-container-high))) !important;
    color: rgb(var(--v-theme-primary)) !important;
}
</style>
