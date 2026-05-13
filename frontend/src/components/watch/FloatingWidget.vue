<script setup lang="ts">
import { computed, onBeforeUnmount, ref } from 'vue'

interface Position {
  x: number
  y: number
}

interface Size {
  width: number
  height: number
}

interface SnapTarget {
  x: number
  y: number
  width: number
  height: number
  label: string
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
    snapped?: string | null
    restoreSize?: Size | null
  }>(),
  {
    minWidth: 320,
    minHeight: 240,
    darkHeader: false,
    containerEl: null,
    snapped: null,
    restoreSize: null,
  },
)

const emit = defineEmits<{
  'update:position': [pos: Position]
  'update:size': [size: Size]
  'update:snapped': [mode: string | null]
  'update:restoreSize': [size: Size | null]
  close: []
  focus: []
  'snap': [target: SnapTarget]
}>()

// --- Drag state ---
const isDragging = ref(false)
const dragStart = ref({ x: 0, y: 0 })
const posStart = ref({ x: 0, y: 0 })

// --- Aero Snap state ---
const snapTarget = ref<SnapTarget | null>(null)
const snapPreview = ref<{ x: number; y: number; w: number; h: number } | null>(null)

const SNAP_THRESHOLD = 12

function detectSnapTarget(clientX: number, clientY: number): SnapTarget | null {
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

  if (nearTop && !nearLeft && !nearRight) {
    return { x: 0, y: 0, width: W, height: H, label: 'maximize' }
  }
  if (nearLeft && !nearTop && !nearBottom) {
    return { x: 0, y: 0, width: Math.floor(W / 2), height: H, label: 'left-half' }
  }
  if (nearRight && !nearTop && !nearBottom) {
    return { x: Math.floor(W / 2), y: 0, width: Math.ceil(W / 2), height: H, label: 'right-half' }
  }
  if (nearTop && nearLeft) {
    return { x: 0, y: 0, width: Math.floor(W / 2), height: Math.floor(H / 2), label: 'tl-quarter' }
  }
  if (nearTop && nearRight) {
    return { x: Math.floor(W / 2), y: 0, width: Math.ceil(W / 2), height: Math.floor(H / 2), label: 'tr-quarter' }
  }
  if (nearBottom && nearLeft) {
    return { x: 0, y: Math.floor(H / 2), width: Math.floor(W / 2), height: Math.ceil(H / 2), label: 'bl-quarter' }
  }
  if (nearBottom && nearRight) {
    return { x: Math.floor(W / 2), y: Math.floor(H / 2), width: Math.ceil(W / 2), height: Math.ceil(H / 2), label: 'br-quarter' }
  }
  return null
}

function onTitlePointerDown(e: PointerEvent): void {
  if (e.button !== 0) return
  emit('focus')

  let startPos = { ...props.position }

  // If snapped, restore previous size and unsnap before dragging
  if (props.snapped && props.restoreSize) {
    const restoredSize = props.restoreSize
    emit('update:size', { ...restoredSize })
    emit('update:snapped', null)
    emit('update:restoreSize', null)

    // Adjust position so the restored widget stays within the workspace
    if (props.containerEl) {
      const rect = props.containerEl.getBoundingClientRect()
      startPos.x = Math.max(0, Math.min(startPos.x, rect.width - restoredSize.width))
      startPos.y = Math.max(0, Math.min(startPos.y, rect.height - 44))
    }
    if (startPos.x !== props.position.x || startPos.y !== props.position.y) {
      emit('update:position', startPos)
    }
  }

  isDragging.value = true
  dragStart.value = { x: e.clientX, y: e.clientY }
  posStart.value = startPos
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

  const target = detectSnapTarget(e.clientX, e.clientY)
  if (target && props.containerEl) {
    snapTarget.value = target
    const containerRect = props.containerEl.getBoundingClientRect()
    snapPreview.value = {
      x: containerRect.left + target.x,
      y: containerRect.top + target.y,
      w: target.width,
      h: target.height,
    }
  } else {
    snapTarget.value = null
    snapPreview.value = null
  }

  const clamped = clampPos(posStart.value.x + dx, posStart.value.y + dy)
  emit('update:position', clamped)
}

function onDragPointerUp(): void {
  isDragging.value = false
  document.removeEventListener('pointermove', onDragPointerMove)
  document.removeEventListener('pointerup', onDragPointerUp)

  if (snapTarget.value) {
    const t = snapTarget.value
    // Save restore size before snapping
    emit('update:restoreSize', { ...props.size })
    emit('update:position', { x: t.x, y: t.y })
    emit('update:size', { width: t.width, height: t.height })
    emit('update:snapped', t.label)
    emit('snap', t)
  }
  snapTarget.value = null
  snapPreview.value = null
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

  // If snapped, unsnap before resizing (restore size, keep position)
  if (props.snapped && props.restoreSize) {
    emit('update:size', { ...props.restoreSize })
    emit('update:snapped', null)
    emit('update:restoreSize', null)
  }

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
  <div class="floating-widget-root">
    <div
      class="floating-widget"
      :class="{ 'floating-widget--snapped': !!snapped }"
      :style="{
        position: 'absolute',
        top: position.y + 'px',
        left: position.x + 'px',
        width: size.width + 'px',
        height: size.height + 'px',
        zIndex: zIndex,
        cursor: cursor,
        transition: snapped ? 'top 0.25s ease, left 0.25s ease, width 0.25s ease, height 0.25s ease' : 'none',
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

      <!-- Resize handles (hidden when snapped — VirtualResizer takes over) -->
      <div
        v-if="!snapped"
        v-for="dir in resizeHandles"
        :key="dir"
        class="resize-handle"
        :class="`resize-handle--${dir}`"
        @pointerdown="onResizePointerDown($event, dir)"
      />
    </div>
  </div>

  <!-- Snap ghost preview -->
  <Teleport v-if="snapPreview" to="body">
    <div
      class="snap-ghost"
      :style="{
        position: 'fixed',
        left: snapPreview.x + 'px',
        top: snapPreview.y + 'px',
        width: snapPreview.w + 'px',
        height: snapPreview.h + 'px',
        zIndex: 9999,
      }"
    />
  </Teleport>
  </div>
</template>

<style scoped>
.floating-widget-root {
  display: contents;
}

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
  transition: border-radius 0.25s ease;
}

.floating-widget--snapped .floating-widget-card {
  border-radius: 4px;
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

/* Snap ghost preview */
:global(.snap-ghost) {
  background: rgba(var(--v-theme-primary), 0.08);
  border: 1.5px solid rgba(var(--v-theme-primary), 0.25);
  border-radius: 12px;
  pointer-events: none;
  animation: snap-ghost-in 0.18s cubic-bezier(0.34, 1.56, 0.64, 1) both;
}

@keyframes snap-ghost-in {
  from { opacity: 0; transform: scale(0.96); }
  to { opacity: 1; transform: scale(1); }
}
</style>
