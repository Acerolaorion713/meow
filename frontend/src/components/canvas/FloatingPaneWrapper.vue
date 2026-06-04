<script setup lang="ts">
import { computed, onBeforeUnmount } from 'vue'
import { canvasPaneMeta } from '@/types/canvasLayout'
import type { CanvasFloatingRect, CanvasWidgetKey } from '@/types/canvasLayout'

type ResizeDirection = 'n' | 'ne' | 'e' | 'se' | 's' | 'sw' | 'w' | 'nw'

const props = defineProps<{
    paneId: CanvasWidgetKey
    rect: CanvasFloatingRect
    bounds: { left: number; top: number; right: number; bottom: number }
}>()

const emit = defineEmits<{
    pin: [key: CanvasWidgetKey]
    close: [key: CanvasWidgetKey]
    focus: [key: CanvasWidgetKey]
    maximize: [key: CanvasWidgetKey]
    updateRect: [key: CanvasWidgetKey, rect: Partial<CanvasFloatingRect>]
}>()

const meta = computed(() => canvasPaneMeta[props.paneId])
const maximizeLabel = computed(() => (props.rect.isMaximized ? '恢复窗口' : '全屏显示'))
const maximizeIcon = computed(() => (props.rect.isMaximized ? 'mdi-fullscreen-exit' : 'mdi-fullscreen'))
const MIN_VISIBLE_WIDTH = 72
const HEADER_HEIGHT = 38

const resizeDirections: ResizeDirection[] = ['n', 'ne', 'e', 'se', 's', 'sw', 'w', 'nw']

let action: 'drag' | 'resize' | null = null
let resizeDirection: ResizeDirection = 'se'
let startPointer = { x: 0, y: 0 }
let startRect: CanvasFloatingRect = {
    x: 0,
    y: 0,
    width: 0,
    height: 0,
    zIndex: 0,
    isMaximized: false,
    restoreRect: null,
    restoreMode: null,
}

function clamp(value: number, min: number, max: number): number {
    return Math.min(Math.max(value, min), Math.max(min, max))
}

function clampRect(rect: CanvasFloatingRect): CanvasFloatingRect {
    const availableWidth = Math.max(meta.value.minWidth, props.bounds.right - props.bounds.left)
    const availableHeight = Math.max(meta.value.minHeight, props.bounds.bottom - props.bounds.top)
    const width = clamp(rect.width, Math.min(meta.value.minWidth, availableWidth), availableWidth)
    const height = clamp(rect.height, Math.min(meta.value.minHeight, availableHeight), availableHeight)
    const x = clamp(rect.x, props.bounds.left - width + MIN_VISIBLE_WIDTH, props.bounds.right - MIN_VISIBLE_WIDTH)
    const y = clamp(rect.y, props.bounds.top, props.bounds.bottom - HEADER_HEIGHT)

    return { ...rect, x, y, width, height }
}

function resizedRect(dx: number, dy: number): CanvasFloatingRect {
    let left = startRect.x
    let top = startRect.y
    let right = startRect.x + startRect.width
    let bottom = startRect.y + startRect.height

    if (resizeDirection.includes('e')) {
        right = clamp(right + dx, left + meta.value.minWidth, props.bounds.right)
    }
    if (resizeDirection.includes('s')) {
        bottom = clamp(bottom + dy, top + meta.value.minHeight, props.bounds.bottom)
    }
    if (resizeDirection.includes('w')) {
        left = clamp(left + dx, props.bounds.left - startRect.width + MIN_VISIBLE_WIDTH, right - meta.value.minWidth)
    }
    if (resizeDirection.includes('n')) {
        top = clamp(top + dy, props.bounds.top, bottom - meta.value.minHeight)
    }

    return clampRect({
        ...startRect,
        x: left,
        y: top,
        width: right - left,
        height: bottom - top,
    })
}

function beginDrag(event: PointerEvent): void {
    beginAction(event, 'drag')
}

function beginResize(event: PointerEvent, direction: ResizeDirection): void {
    resizeDirection = direction
    beginAction(event, 'resize')
}

function beginAction(event: PointerEvent, nextAction: 'drag' | 'resize'): void {
    action = nextAction
    startPointer = { x: event.clientX, y: event.clientY }
    startRect = { ...props.rect }
    emit('focus', props.paneId)
    document.addEventListener('pointermove', onPointerMove)
    document.addEventListener('pointerup', endAction)
    document.body.classList.add(nextAction === 'drag' ? 'is-floating-pane-dragging' : 'is-floating-pane-resizing')
    ;(event.currentTarget as HTMLElement).setPointerCapture(event.pointerId)
    event.preventDefault()
}

function onPointerMove(event: PointerEvent): void {
    if (!action) return

    const dx = event.clientX - startPointer.x
    const dy = event.clientY - startPointer.y

    if (action === 'drag') {
        emit('updateRect', props.paneId, clampRect({ ...startRect, x: startRect.x + dx, y: startRect.y + dy }))
        return
    }

    emit('updateRect', props.paneId, resizedRect(dx, dy))
}

function endAction(): void {
    action = null
    document.removeEventListener('pointermove', onPointerMove)
    document.removeEventListener('pointerup', endAction)
    document.body.classList.remove('is-floating-pane-dragging')
    document.body.classList.remove('is-floating-pane-resizing')
}

onBeforeUnmount(endAction)
</script>

<template>
    <section
        class="floating-pane"
        :class="{ 'floating-pane--dark': meta.dark }"
        :style="{
            left: `${rect.x}px`,
            top: `${rect.y}px`,
            width: `${rect.width}px`,
            height: `${rect.height}px`,
            zIndex: rect.zIndex,
        }"
        @pointerdown="emit('focus', paneId)"
    >
        <div
            class="floating-pane__bar"
            :class="{ 'floating-pane__bar--dark': meta.dark }"
            @pointerdown="beginDrag"
            @dblclick="emit('maximize', paneId)"
        >
            <div class="floating-pane__title">
                <v-icon :icon="meta.icon" size="14" />
                <span>{{ meta.title }}</span>
            </div>
            <div class="floating-pane__actions">
                <v-tooltip text="固定回工作区" location="bottom">
                    <template #activator="{ props: tooltipProps }">
                        <v-btn
                            v-bind="tooltipProps"
                            class="floating-pane__action"
                            icon="mdi-pin-outline"
                            variant="text"
                            density="compact"
                            size="x-small"
                            aria-label="固定回工作区"
                            @pointerdown.stop
                            @click.stop="emit('pin', paneId)"
                        />
                    </template>
                </v-tooltip>
                <v-tooltip :text="maximizeLabel" location="bottom">
                    <template #activator="{ props: tooltipProps }">
                        <v-btn
                            v-bind="tooltipProps"
                            class="floating-pane__action"
                            :icon="maximizeIcon"
                            variant="text"
                            density="compact"
                            size="x-small"
                            :aria-label="maximizeLabel"
                            @pointerdown.stop
                            @click.stop="emit('maximize', paneId)"
                        />
                    </template>
                </v-tooltip>
                <v-btn
                    class="floating-pane__action"
                    icon="mdi-close"
                    variant="text"
                    density="compact"
                    size="x-small"
                    aria-label="关闭组件"
                    @pointerdown.stop
                    @click.stop="emit('close', paneId)"
                />
            </div>
        </div>

        <div class="floating-pane__body">
            <slot />
        </div>

        <button
            v-for="direction in resizeDirections"
            :key="direction"
            class="floating-pane__resize"
            :class="`floating-pane__resize--${direction}`"
            aria-label="调整浮窗大小"
            @pointerdown="beginResize($event, direction)"
        />
    </section>
</template>

<style scoped>
.floating-pane {
    position: fixed;
    display: flex;
    flex-direction: column;
    min-width: 0;
    min-height: 0;
    overflow: hidden;
    border: 1px solid rgba(var(--v-theme-on-surface), 0.12);
    border-radius: 10px;
    background: rgb(var(--v-theme-surface));
    box-shadow: 0 18px 44px rgba(15, 23, 42, 0.2);
    color: rgb(var(--v-theme-on-surface));
    transition: box-shadow 0.15s ease, border-color 0.15s ease;
    pointer-events: auto;
}

.floating-pane--dark {
    background: #050505;
    color: #fff;
    border-color: rgba(255, 255, 255, 0.12);
}

.floating-pane__bar {
    display: flex;
    align-items: center;
    justify-content: space-between;
    height: 38px;
    padding: 0 12px 0 16px;
    flex: 0 0 auto;
    border-bottom: 1px solid rgba(var(--v-theme-on-surface), 0.08);
    background: rgba(var(--v-theme-on-surface), 0.018);
    cursor: move;
    user-select: none;
    touch-action: none;
}

.floating-pane__bar--dark {
    border-bottom-color: rgba(255, 255, 255, 0.08);
    background: #030712;
}

.floating-pane__title {
    display: flex;
    align-items: center;
    gap: 8px;
    min-width: 0;
    color: rgba(var(--v-theme-on-surface), 0.58);
    font-size: 11px;
    font-weight: 800;
    letter-spacing: 0.08em;
    text-transform: uppercase;
    pointer-events: none;
}

.floating-pane__bar--dark .floating-pane__title {
    color: #9ca3af;
}

.floating-pane__title span {
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
}

.floating-pane__actions {
    display: flex;
    align-items: center;
    gap: 9px;
    flex: 0 0 auto;
}

.floating-pane__action {
    width: 28px !important;
    height: 28px !important;
    min-width: 28px !important;
    border-radius: 999px !important;
    background: transparent !important;
    color: rgba(var(--v-theme-on-surface), 0.56) !important;
    transition: background-color 0.18s ease, color 0.18s ease, opacity 0.18s ease, transform 0.18s ease;
}

.floating-pane__action:hover {
    color: rgb(var(--v-theme-primary)) !important;
    background: transparent !important;
    transform: translateY(-1px);
}

.floating-pane__action:active {
    transform: translateY(1px) scale(0.98);
}

.floating-pane__action:disabled {
    opacity: 0.6;
    transform: none;
}

.floating-pane__bar--dark .floating-pane__action {
    color: rgba(255, 255, 255, 0.62) !important;
}

.floating-pane__body {
    display: flex;
    flex: 1;
    min-height: 0;
    overflow: hidden;
    flex-direction: column;
}

.floating-pane__resize {
    position: absolute;
    border: 0;
    background: transparent;
    touch-action: none;
}

.floating-pane__resize--n,
.floating-pane__resize--s {
    left: 10px;
    right: 10px;
    height: 8px;
    cursor: ns-resize;
}

.floating-pane__resize--n {
    top: 0;
}

.floating-pane__resize--s {
    bottom: 0;
}

.floating-pane__resize--e,
.floating-pane__resize--w {
    top: 10px;
    bottom: 10px;
    width: 8px;
    cursor: ew-resize;
}

.floating-pane__resize--e {
    right: 0;
}

.floating-pane__resize--w {
    left: 0;
}

.floating-pane__resize--ne,
.floating-pane__resize--se,
.floating-pane__resize--sw,
.floating-pane__resize--nw {
    width: 16px;
    height: 16px;
}

.floating-pane__resize--ne {
    top: 0;
    right: 0;
    cursor: nesw-resize;
}

.floating-pane__resize--se {
    right: 0;
    bottom: 0;
    cursor: nwse-resize;
}

.floating-pane__resize--sw {
    bottom: 0;
    left: 0;
    cursor: nesw-resize;
}

.floating-pane__resize--nw {
    top: 0;
    left: 0;
    cursor: nwse-resize;
}

.floating-pane__resize--se::after {
    content: '';
    position: absolute;
    right: 1px;
    bottom: 1px;
    width: 14px;
    height: 14px;
    background: linear-gradient(135deg, transparent 0 48%, rgba(var(--v-theme-on-surface), 0.24) 50% 58%, transparent 60%);
    opacity: 0.65;
}

.floating-pane__resize:hover::after {
    opacity: 1;
}

:global(body.is-floating-pane-dragging),
:global(body.is-floating-pane-resizing) {
    user-select: none;
}

:global(body.is-floating-pane-dragging) {
    cursor: move;
}

:global(body.is-floating-pane-resizing) {
    cursor: nwse-resize;
}
</style>
