<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import type { GhostZone } from '@/stores/widgetLayout'

interface Position {
  x: number
  y: number
}

interface Size {
  width: number
  height: number
}

const props = withDefaults(
  defineProps<{
    position: Position
    size: Size
    minWidth?: number
    minHeight?: number
    zIndex: number
    title: string
    icon: string
    darkHeader?: boolean
    containerEl?: HTMLElement | null
    widgetKey?: string
    tearOffDragKey?: string | null
    tearOffDragSeq?: number
    tearOffDragPos?: { x: number; y: number }
  }>(),
  {
    minWidth: 320,
    minHeight: 240,
    darkHeader: false,
    containerEl: null,
    widgetKey: '',
    tearOffDragKey: null,
    tearOffDragSeq: 0,
    tearOffDragPos: () => ({ x: 0, y: 0 }),
  },
)

const emit = defineEmits<{
  'update:position': [pos: Position]
  'update:size': [size: Size]
  close: []
  focus: []
  'ghost-zone': [zone: GhostZone]
  'snap-to-tiling': [zone: GhostZone]
}>()

// --- Drag state ---
const isDragging = ref(false)
const dragStart = ref({ x: 0, y: 0 })
const posStart = ref({ x: 0, y: 0 })
const lastDragPos = ref({ x: 0, y: 0 })

const SNAP_THRESHOLD = 20

function detectEdge(clientX: number, clientY: number): GhostZone {
  if (!props.containerEl) return null
  const rect = props.containerEl.getBoundingClientRect()
  const W = rect.width
  const H = rect.height
  const rx = clientX - rect.left
  const ry = clientY - rect.top

  const nearTop = ry < SNAP_THRESHOLD
  const nearBottom = ry > H - SNAP_THRESHOLD
  const nearLeft = rx < SNAP_THRESHOLD
  const nearRight = rx > W - SNAP_THRESHOLD

  // Corner zones
  if (nearTop && nearLeft) return 'left-top'
  if (nearTop && nearRight) return 'right-top'
  if (nearBottom && nearLeft) return 'left-bottom'
  if (nearBottom && nearRight) return 'right-bottom'

  // Side zones
  if (nearLeft) return 'left'
  if (nearRight) return 'right'

  // Top edge (not at corners) — maximize / fullscreen
  if (nearTop) return 'top'

  return null
}

function onTitlePointerDown(e: PointerEvent): void {
  if (e.button !== 0) return
  emit('focus')

  isDragging.value = true
  dragStart.value = { x: e.clientX, y: e.clientY }
  posStart.value = { ...props.position }
  document.addEventListener('pointermove', onDragPointerMove)
  document.addEventListener('pointerup', onDragPointerUp)
  e.preventDefault()
}

function clampPos(x: number, y: number): { x: number; y: number } {
  if (!props.containerEl) return { x, y }
  const rect = props.containerEl.getBoundingClientRect()
  const minVisible = 100
  const titleH = 44
  return {
    x: Math.max(-(props.size.width - minVisible), Math.min(x, rect.width - minVisible)),
    y: Math.max(0, Math.min(y, rect.height - titleH)),
  }
}

function onDragPointerMove(e: PointerEvent): void {
  if (!isDragging.value) return
  const dx = e.clientX - dragStart.value.x
  const dy = e.clientY - dragStart.value.y

  lastDragPos.value = { x: e.clientX, y: e.clientY }

  const zone = detectEdge(e.clientX, e.clientY)
  emit('ghost-zone', zone)

  const clamped = clampPos(posStart.value.x + dx, posStart.value.y + dy)
  emit('update:position', clamped)
}

function onDragPointerUp(): void {
  isDragging.value = false
  document.removeEventListener('pointermove', onDragPointerMove)
  document.removeEventListener('pointerup', onDragPointerUp)

  const zone = detectEdge(lastDragPos.value.x, lastDragPos.value.y)
  if (zone) {
    emit('snap-to-tiling', zone)
  }

  emit('ghost-zone', null)
}

// --- Continuous drag after tear-off ---
const lastTearOffSeq = ref(0)

watch(
  () => props.tearOffDragSeq,
  (seq) => {
    if (seq && seq !== lastTearOffSeq.value && props.widgetKey === props.tearOffDragKey) {
      lastTearOffSeq.value = seq
      startDragFromTearOff()
    }
  },
)

function startDragFromTearOff(): void {
  if (isDragging.value) return
  const pos = props.tearOffDragPos ?? { x: 0, y: 0 }
  emit('focus')
  isDragging.value = true
  dragStart.value = { x: pos.x, y: pos.y }
  posStart.value = { ...props.position }
  lastDragPos.value = { x: pos.x, y: pos.y }
  document.addEventListener('pointermove', onDragPointerMove)
  document.addEventListener('pointerup', onDragPointerUp)
}

// --- Resize state ---
const isResizing = ref(false)
const resizeDir = ref('')
const resizeStart = ref({ x: 0, y: 0 })
const sizeStart = ref({ width: 0, height: 0 })
const posResizeStart = ref({ x: 0, y: 0 })

const resizeHandles = ['n', 's', 'e', 'w', 'ne', 'nw', 'se', 'sw'] as const

function onResizePointerDown(e: PointerEvent, dir: string): void {
  e.preventDefault()
  e.stopPropagation()
  emit('focus')

  isResizing.value = true
  resizeDir.value = dir
  resizeStart.value = { x: e.clientX, y: e.clientY }
  sizeStart.value = { ...props.size }
  posResizeStart.value = { ...props.position }
  document.addEventListener('pointermove', onResizePointerMove)
  document.addEventListener('pointerup', onResizePointerUp)
}

function onResizePointerMove(e: PointerEvent): void {
  if (!isResizing.value) return
  const dx = e.clientX - resizeStart.value.x
  const dy = e.clientY - resizeStart.value.y
  const dir = resizeDir.value
  const minW = props.minWidth
  const minH = props.minHeight

  let newW = sizeStart.value.width
  let newH = sizeStart.value.height
  let newX = posResizeStart.value.x
  let newY = posResizeStart.value.y

  if (dir.includes('e')) newW = Math.max(minW, sizeStart.value.width + dx)
  if (dir.includes('w')) {
    newW = Math.max(minW, sizeStart.value.width - dx)
    newX = posResizeStart.value.x + (sizeStart.value.width - newW)
  }
  if (dir.includes('s')) newH = Math.max(minH, sizeStart.value.height + dy)
  if (dir.includes('n')) {
    newH = Math.max(minH, sizeStart.value.height - dy)
    newY = posResizeStart.value.y + (sizeStart.value.height - newH)
  }

  const clamped = clampPos(newX, newY)
  emit('update:size', { width: newW, height: newH })
  emit('update:position', clamped)
}

function onResizePointerUp(): void {
  isResizing.value = false
  resizeDir.value = ''
  document.removeEventListener('pointermove', onResizePointerMove)
  document.removeEventListener('pointerup', onResizePointerUp)
}

onBeforeUnmount(() => {
  document.removeEventListener('pointermove', onDragPointerMove)
  document.removeEventListener('pointerup', onDragPointerUp)
  document.removeEventListener('pointermove', onResizePointerMove)
  document.removeEventListener('pointerup', onResizePointerUp)
})

const cursor = computed(() => {
  if (isDragging.value) return 'grabbing'
  return 'auto'
})
</script>

<template>
  <div
    class="floating-widget"
    :style="{
      position: 'absolute',
      top: position.y + 'px',
      left: position.x + 'px',
      width: size.width + 'px',
      height: size.height + 'px',
      zIndex: zIndex,
      cursor: cursor,
    }"
    @pointerdown="emit('focus')"
  >
    <div class="floating-widget-card">
      <!-- Title bar -->
      <div
        class="widget-title-bar"
        :class="{ 'widget-title-bar--dark': darkHeader }"
        @pointerdown="onTitlePointerDown"
      >
        <div class="widget-title-bar__left">
          <v-icon :icon="icon" size="16" class="mr-2" :color="darkHeader ? '#60a5fa' : undefined" />
          <span>{{ title }}</span>
        </div>
        <button class="widget-close-btn" @pointerdown.stop @click.stop="emit('close')">
          <v-icon icon="mdi-close" size="16" />
        </button>
      </div>

      <!-- Content -->
      <div class="widget-content" @pointerdown="emit('focus')">
        <slot />
      </div>

      <!-- Resize handles -->
      <div
        v-for="dir in resizeHandles"
        :key="dir"
        class="resize-handle"
        :class="`resize-handle--${dir}`"
        @pointerdown="onResizePointerDown($event, dir)"
      />
    </div>
  </div>
</template>

<style scoped>
.floating-widget {
  pointer-events: auto;
  user-select: none;
}

.floating-widget-card {
  display: flex;
  flex-direction: column;
  width: 100%;
  height: 100%;
  border-radius: 16px;
  overflow: hidden;
  background: rgba(var(--v-theme-surface), 0.96);
  backdrop-filter: blur(16px);
  -webkit-backdrop-filter: blur(16px);
  box-shadow: 0 8px 40px rgba(0, 0, 0, 0.14);
  border: 1px solid rgba(var(--v-theme-on-surface), 0.08);
  position: relative;
}

.widget-title-bar {
  height: 44px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 16px;
  cursor: grab;
  border-bottom: 1px solid rgba(var(--v-theme-on-surface), 0.06);
  background: rgba(var(--v-theme-surface), 0.9);
  flex-shrink: 0;
  touch-action: none;
}

.widget-title-bar:active { cursor: grabbing; }

.widget-title-bar--dark {
  background: #0a0a0a;
  border-bottom-color: rgba(255, 255, 255, 0.06);
  color: #fff;
}

.widget-title-bar__left {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  font-weight: 700;
  pointer-events: none;
  min-width: 0;
  overflow: hidden;
}

.widget-title-bar__left span {
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.widget-close-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  border: none;
  border-radius: 8px;
  background: transparent;
  color: rgba(var(--v-theme-on-surface), 0.5);
  cursor: pointer;
  transition: all 0.15s;
  flex-shrink: 0;
  touch-action: auto;
}

.widget-close-btn:hover {
  background: rgba(var(--v-theme-error), 0.1);
  color: rgb(var(--v-theme-error));
}

.widget-title-bar--dark .widget-close-btn { color: rgba(255, 255, 255, 0.4); }
.widget-title-bar--dark .widget-close-btn:hover {
  background: rgba(255, 255, 255, 0.1);
  color: #fff;
}

.widget-content {
  flex: 1;
  overflow: hidden;
  display: flex;
  flex-direction: column;
}

/* Resize handles */
.resize-handle { position: absolute; z-index: 10; }

.resize-handle--n, .resize-handle--s {
  left: 8px; right: 8px; height: 6px; cursor: ns-resize;
}
.resize-handle--n { top: -3px; }
.resize-handle--s { bottom: -3px; }

.resize-handle--e, .resize-handle--w {
  top: 8px; bottom: 8px; width: 6px; cursor: ew-resize;
}
.resize-handle--e { right: -3px; }
.resize-handle--w { left: -3px; }

.resize-handle--ne, .resize-handle--nw,
.resize-handle--se, .resize-handle--sw {
  width: 10px; height: 10px;
}
.resize-handle--ne { top: -3px; right: -3px; cursor: nesw-resize; }
.resize-handle--nw { top: -3px; left: -3px; cursor: nwse-resize; }
.resize-handle--se { bottom: -3px; right: -3px; cursor: nwse-resize; }
.resize-handle--sw { bottom: -3px; left: -3px; cursor: nesw-resize; }
</style>
