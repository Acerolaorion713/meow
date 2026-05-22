<script setup lang="ts">
import { computed, ref } from 'vue'
import type { CanvasPresetKey, CanvasWidgetKey } from '@/types/canvasLayout'

type HubMode = 'main' | 'presets'

interface HubItem {
    key: string
    label: string
    icon: string
    active?: boolean
    action: () => void
}

const props = defineProps<{
    openWidgets: CanvasWidgetKey[]
    position: { x: number; y: number }
}>()

const emit = defineEmits<{
    toggle: [key: CanvasWidgetKey]
    preset: [key: CanvasPresetKey]
    'update:position': [position: { x: number; y: number }]
}>()

const isOpen = ref(false)
const mode = ref<HubMode>('main')
const dragging = ref(false)
const moved = ref(false)

let startPointer = { x: 0, y: 0 }
let startPosition = { x: 0, y: 0 }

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

const items = computed<HubItem[]>(() => {
    if (mode.value === 'presets') {
        return [
            {
                key: 'back',
                label: 'Back',
                icon: 'mdi-chevron-left',
                action: () => {
                    mode.value = 'main'
                },
            },
            ...presetItems.map((item) => ({
                ...item,
                action: () => {
                    emit('preset', item.key)
                    isOpen.value = false
                    mode.value = 'main'
                },
            })),
        ]
    }

    return [
        ...widgetItems.map((item) => ({
            ...item,
            active: props.openWidgets.includes(item.key),
            action: () => { emit('toggle', item.key) },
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

function clampPosition(x: number, y: number): { x: number; y: number } {
    return {
        x: Math.max(12, Math.min(x, window.innerWidth - 68)),
        y: Math.max(12, Math.min(y, window.innerHeight - 68)),
    }
}

function onPointerDown(event: PointerEvent): void {
    dragging.value = true
    moved.value = false
    startPointer = { x: event.clientX, y: event.clientY }
    startPosition = { ...props.position }
    window.addEventListener('pointermove', onPointerMove)
    window.addEventListener('pointerup', onPointerUp)
    ;(event.currentTarget as HTMLElement).setPointerCapture(event.pointerId)
}

function onPointerMove(event: PointerEvent): void {
    if (!dragging.value) return
    const dx = event.clientX - startPointer.x
    const dy = event.clientY - startPointer.y
    if (Math.abs(dx) + Math.abs(dy) > 4) moved.value = true
    emit('update:position', clampPosition(startPosition.x + dx, startPosition.y + dy))
}

function onPointerUp(): void {
    dragging.value = false
    window.removeEventListener('pointermove', onPointerMove)
    window.removeEventListener('pointerup', onPointerUp)
}

function toggleHub(): void {
    if (moved.value) return
    isOpen.value = !isOpen.value
    mode.value = 'main'
}

function itemStyle(index: number): Record<string, string> {
    const radius = 82
    const angle = index * ((Math.PI * 2) / items.value.length) - Math.PI / 2
    return {
        transform: `translate(${String(Math.cos(angle) * radius)}px, ${String(Math.sin(angle) * radius)}px)`,
    }
}
</script>

<template>
    <Teleport to="body">
        <div
            class="canvas-hub"
            :class="{ 'canvas-hub--dragging': dragging }"
            :style="{ left: `${position.x}px`, top: `${position.y}px` }"
        >
            <template v-if="isOpen">
                <v-btn
                    v-for="(item, index) in items"
                    :key="item.key"
                    class="canvas-hub__item"
                    :class="{ 'canvas-hub__item--active': item.active }"
                    :style="itemStyle(index)"
                    :title="item.label"
                    icon
                    density="comfortable"
                    @click.stop="item.action"
                >
                    <v-icon :icon="item.icon" size="22" />
                </v-btn>
            </template>

            <v-btn
                class="canvas-hub__main"
                :class="{ 'canvas-hub__main--open': isOpen }"
                icon
                size="large"
                @pointerdown="onPointerDown"
                @click.stop="toggleHub"
            >
                <v-icon :icon="isOpen ? 'mdi-close' : 'mdi-tune-variant'" size="26" />
            </v-btn>
        </div>
    </Teleport>
</template>

<style scoped>
.canvas-hub {
    position: fixed;
    z-index: 2147483647;
    width: 56px;
    height: 56px;
    touch-action: none;
    isolation: isolate;
    pointer-events: none;
}

.canvas-hub__main {
    position: relative;
    z-index: 2;
    width: 56px !important;
    height: 56px !important;
    min-width: 56px !important;
    border: 1px solid rgba(var(--v-theme-primary), 0.34);
    border-radius: 50% !important;
    background: rgb(var(--v-theme-primary)) !important;
    color: rgb(var(--v-theme-on-primary)) !important;
    box-shadow: 0 18px 44px rgba(var(--v-theme-primary), 0.28);
    cursor: grab;
    pointer-events: auto;
    overflow: hidden;
}

.canvas-hub__main :deep(.v-btn__overlay),
.canvas-hub__main :deep(.v-btn__underlay),
.canvas-hub__item :deep(.v-btn__overlay),
.canvas-hub__item :deep(.v-btn__underlay) {
    border-radius: 50% !important;
}

.canvas-hub__main--open {
    background: rgb(var(--v-theme-on-surface)) !important;
    color: rgb(var(--v-theme-surface)) !important;
}

.canvas-hub--dragging .canvas-hub__main {
    cursor: grabbing;
}

.canvas-hub__item {
    position: absolute;
    top: 4px;
    left: 4px;
    width: 48px !important;
    height: 48px !important;
    min-width: 48px !important;
    border: 2px solid rgba(var(--v-theme-on-surface), 0.08);
    border-radius: 50% !important;
    background: rgb(var(--v-theme-surface)) !important;
    color: rgba(var(--v-theme-on-surface), 0.68) !important;
    box-shadow: 0 12px 28px rgba(0, 0, 0, 0.14);
    pointer-events: auto;
    overflow: hidden;
    opacity: 1;
    animation: canvas-hub-pop 0.18s ease both;
    transition: background-color 0.16s ease, color 0.16s ease, border-color 0.16s ease,
        transform 0.18s ease;
}

.canvas-hub__item:hover {
    background: rgba(var(--v-theme-on-surface), 0.04) !important;
    color: rgb(var(--v-theme-on-surface)) !important;
}

.canvas-hub__item--active {
    border-color: rgb(var(--v-theme-primary));
    background: rgba(var(--v-theme-primary), 0.1) !important;
    color: rgb(var(--v-theme-primary)) !important;
}

@keyframes canvas-hub-pop {
    from {
        opacity: 0;
        scale: 0.72;
    }

    to {
        opacity: 1;
        scale: 1;
    }
}
</style>
