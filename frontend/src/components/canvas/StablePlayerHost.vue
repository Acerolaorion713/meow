<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import VideoPlayerPane from '@/components/player/VideoPlayerPane.vue'
import type { CanvasLayoutNode, CanvasPaneState } from '@/types/canvasLayout'

const props = defineProps<{
    playerPane: CanvasPaneState
    layout: CanvasLayoutNode | null
    mode?: 'learning' | 'preview'
    readonly?: boolean
    disableProgress?: boolean
}>()

const hostRect = ref({
    left: 0,
    top: 0,
    width: 1,
    height: 1,
})
const hasAnchor = ref(false)
let frameId = 0
let observedAnchor: HTMLElement | null = null
let resizeObserver: ResizeObserver | null = null

const anchorName = computed(() => (props.playerPane.mode === 'floating' ? 'floating' : 'pinned'))
const hostStyle = computed(() => ({
    left: `${String(hostRect.value.left)}px`,
    top: `${String(hostRect.value.top)}px`,
    width: `${String(hostRect.value.width)}px`,
    height: `${String(hostRect.value.height)}px`,
    zIndex: props.playerPane.mode === 'floating' ? props.playerPane.floating.zIndex : 5,
}))

function currentAnchor(): HTMLElement | null {
    if (!props.playerPane.visible) return null
    return document.querySelector<HTMLElement>(`[data-canvas-player-anchor="${anchorName.value}"]`)
}

function measureAnchor(anchor: HTMLElement | null): void {
    if (!anchor) {
        hasAnchor.value = false
        return
    }

    const rect = anchor.getBoundingClientRect()
    const hasSize = rect.width > 0 && rect.height > 0
    hasAnchor.value = hasSize
    if (!hasSize) return

    hostRect.value = {
        left: rect.left,
        top: rect.top,
        width: rect.width,
        height: rect.height,
    }
}

function observeAnchor(anchor: HTMLElement | null): void {
    if (observedAnchor === anchor) return
    resizeObserver?.disconnect()
    observedAnchor = anchor

    if (!anchor) return
    resizeObserver = new ResizeObserver(() => {
        scheduleSync()
    })
    resizeObserver.observe(anchor)
}

function syncToAnchor(): void {
    frameId = 0
    const anchor = currentAnchor()
    observeAnchor(anchor)
    measureAnchor(anchor)
}

function scheduleSync(): void {
    if (frameId) window.cancelAnimationFrame(frameId)
    frameId = window.requestAnimationFrame(syncToAnchor)
}

watch(
    () => [
        props.playerPane.visible,
        props.playerPane.mode,
        props.playerPane.floating.x,
        props.playerPane.floating.y,
        props.playerPane.floating.width,
        props.playerPane.floating.height,
        props.playerPane.floating.zIndex,
        props.playerPane.floating.isMaximized,
    ],
    () => {
        void nextTick(scheduleSync)
    },
    { flush: 'post' },
)

watch(
    () => props.layout,
    () => {
        void nextTick(scheduleSync)
    },
    { deep: true, flush: 'post' },
)

onMounted(() => {
    scheduleSync()
    window.addEventListener('resize', scheduleSync)
})

onBeforeUnmount(() => {
    if (frameId) window.cancelAnimationFrame(frameId)
    resizeObserver?.disconnect()
    window.removeEventListener('resize', scheduleSync)
})
</script>

<template>
    <div
        class="stable-player-host"
        :class="{ 'stable-player-host--hidden': !hasAnchor || !playerPane.visible }"
        :style="hostStyle"
    >
        <VideoPlayerPane :mode="mode" :readonly="readonly" :disable-progress="disableProgress" />
    </div>
</template>

<style scoped>
.stable-player-host {
    position: fixed;
    display: flex;
    min-width: 0;
    min-height: 0;
    overflow: hidden;
    pointer-events: auto;
}

.stable-player-host--hidden {
    visibility: hidden;
    pointer-events: none;
}

.stable-player-host :deep(.video-player-pane),
.stable-player-host :deep(.video-player-pane__player),
.stable-player-host :deep(.plyr-player) {
    width: 100%;
    height: 100%;
}
</style>
